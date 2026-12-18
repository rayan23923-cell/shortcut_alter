package com.shortcutalter.core.engine

import com.shortcutalter.core.model.ActionStep
import com.shortcutalter.core.model.Shortcut
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

sealed interface RunResult {
    /**
     * [alreadyShown] is true when a "Show Result" step during the run already put this
     * exact [output] on screen, so the caller shouldn't pop it up a second time.
     */
    data class Success(val output: Value, val stepsExecuted: Int, val alreadyShown: Boolean = false) : RunResult {
        /**
         * What a screen should show once the run ends, or null when there is nothing
         * worth showing: no output, blank text (an empty dialog helps no one), or a
         * value the run already showed itself.
         */
        val presentableOutput: Value?
            get() = output.takeIf { !alreadyShown && !it.isBlankResult() }
    }
    data class Failure(val message: String, val stepIndex: Int?) : RunResult
    data object Cancelled : RunResult
}

fun interface RunListener {
    /** Called before each step runs; [index] is the step's position in [Shortcut.actions]. */
    fun onStep(index: Int, step: ActionStep)
}

/**
 * Interprets a [Shortcut]. Runs are cooperative: cancelling the calling coroutine
 * stops the shortcut at the next step boundary (or inside a suspending action).
 *
 * [lookup] backs `scripting.run_shortcut` — finding another shortcut by name or id
 * is the caller's job (it needs repository access :core doesn't have), but *running*
 * it recursively, with cycle detection, is the runner's own job, done via
 * [ExecutionContext.runNested]. The default `{ null }` leaves nested runs unsupported
 * (every lookup "fails"), which surfaces as a clear per-step error rather than a
 * silent no-op — the same shape [ActionRegistry.handler] returning null already has.
 */
class ShortcutRunner(
    private val registry: ActionRegistry,
    private val lookup: suspend (nameOrId: String) -> Shortcut? = { null },
    private val maxSteps: Int = 100_000,
) {
    private object StopSignal : Throwable()

    private class StepFailure(val index: Int, override val message: String, cause: Throwable?) : Exception(message, cause)

    suspend fun run(
        shortcut: Shortcut,
        interaction: UserInteraction,
        input: Value = Value.Empty,
        listener: RunListener = RunListener { _, _ -> },
    ): RunResult {
        val recorder = ShownResultRecorder(interaction)
        val result = run(shortcut, recorder, input, listener, callChain = emptyList())
        return if (result is RunResult.Success && recorder.wasShown(result.output)) result.copy(alreadyShown = true) else result
    }

    /** Passes every call through, remembering the values "Show Result" put on screen. */
    private class ShownResultRecorder(private val delegate: UserInteraction) : UserInteraction by delegate {
        private val shown = mutableListOf<Value>()

        override suspend fun showResult(title: String, value: Value) {
            shown += value
            delegate.showResult(title, value)
        }

        fun wasShown(value: Value) = shown.any { it == value }
    }

    private suspend fun run(
        shortcut: Shortcut,
        interaction: UserInteraction,
        input: Value,
        listener: RunListener,
        callChain: List<String>,
    ): RunResult {
        val tree = try {
            BlockParser.parse(shortcut.actions)
        } catch (e: ShortcutException) {
            return RunResult.Failure(e.message.orEmpty(), null)
        }
        val indexById = shortcut.actions.withIndex().associate { (i, step) -> step.id to i }
        val chain = callChain + shortcut.id
        val context = ExecutionContext(
            shortcutInput = input,
            interaction = interaction,
            runNested = { nameOrId, nestedInput ->
                val target = lookup(nameOrId)
                    ?: throw ShortcutException("No shortcut named or with id \"$nameOrId\" was found")
                if (target.id in chain) {
                    throw ShortcutException(
                        "\"${target.name}\" can't run itself, directly or through another shortcut — that would loop forever",
                    )
                }
                when (val result = run(target, interaction, nestedInput, listener, chain)) {
                    is RunResult.Success -> result.output
                    is RunResult.Failure -> throw ShortcutException(result.message)
                    RunResult.Cancelled -> throw UserCancelledException()
                }
            },
        )
        val run = Run(context, indexById, listener)

        return try {
            run.block(tree)
            RunResult.Success(run.context.lastResult, run.steps)
        } catch (_: StopSignal) {
            RunResult.Success(run.context.lastResult, run.steps)
        } catch (_: UserCancelledException) {
            RunResult.Cancelled
        } catch (e: StepFailure) {
            RunResult.Failure(e.message, e.index)
        }
    }

    private inner class Run(
        val context: ExecutionContext,
        val indexById: Map<String, Int>,
        val listener: RunListener,
    ) {
        var steps = 0

        suspend fun block(nodes: List<Node>) {
            for (node in nodes) node(node)
        }

        private suspend fun node(node: Node) {
            val index = indexById.getValue(node.step.id)
            coroutineContext.ensureActive()
            if (++steps > maxSteps) throw StepFailure(index, "Stopped after $maxSteps steps (infinite loop?)", null)
            listener.onStep(index, node.step)

            try {
                when (node) {
                    is Node.Leaf -> leaf(node.step)
                    is Node.If -> {
                        val input = resolve(node.step)
                        val holds = ControlFlow.evaluate(input.value("left"), input.text("operator"), input.value("right"))
                        block(if (holds) node.then else node.otherwise)
                    }
                    is Node.Repeat -> repeat(node)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: StopSignal) {
                throw e
            } catch (e: UserCancelledException) {
                throw e
            } catch (e: StepFailure) {
                throw e
            } catch (e: Exception) {
                val title = registry.definition(node.step.type)?.title ?: node.step.type
                throw StepFailure(index, "$title: ${e.message ?: e::class.simpleName}", e)
            }
        }

        private suspend fun leaf(step: ActionStep) {
            if (step.type == ControlFlow.STOP) throw StopSignal
            val handler = registry.handler(step.type)
                ?: throw ShortcutException("This action isn't available on this device (${step.type})")
            if (handler.definition.sensitive) {
                val allowed = context.interaction.confirm(
                    handler.definition.title,
                    "This step (${handler.definition.title}) can be hard to undo. Run it?",
                )
                if (!allowed) throw UserCancelledException()
            }
            context.lastResult = handler.execute(resolve(step), context)
        }

        private suspend fun repeat(node: Node.Repeat) {
            val input = resolve(node.step)
            val items: List<Value> = if (node.step.type == ControlFlow.REPEAT_EACH) {
                input.value("items").asList()
            } else {
                val count = input.int("count")
                if (count < 0 || count > ControlFlow.MAX_REPEAT) {
                    throw ShortcutException("Repeat count must be between 0 and ${ControlFlow.MAX_REPEAT}")
                }
                List(count) { Value.Empty }
            }
            val results = ArrayList<Value>(items.size)
            items.forEachIndexed { i, item ->
                context.setLoopVariable(ExecutionContext.REPEAT_INDEX, Value.Number(i + 1.0))
                context.setLoopVariable(ExecutionContext.REPEAT_ITEM, item)
                block(node.body)
                results += context.lastResult
            }
            context.lastResult = Value.ListValue(results)
        }

        private fun resolve(step: ActionStep): ActionInput {
            val specs = registry.definition(step.type)?.params.orEmpty()
            val keys = specs.map { it.key } + step.params.keys
            val values = keys.distinct().associateWith { key ->
                val raw = step.params[key] ?: specs.first { it.key == key }.default
                Interpolator.resolve(raw, context::getVariable)
            }
            return ActionInput(values)
        }
    }
}
