package com.shortcutalter.app.widget

/**
 * Outline of the robot's head. The face screen is fitted inside whichever outline is
 * chosen, so every shape keeps the same eyes/mouth layout.
 */
enum class RobotHeadShape {
    /** Soft rounded rectangle: the original look. */
    ROUNDED,

    /** Near-circular oval: the most toy-like, friendliest silhouette. */
    ROUND,

    /** Boxy tin-toy head with a small corner radius and four rivets. */
    SQUARE,

    /** Domed astronaut helmet sitting inside a translucent glass ring. */
    HELMET
}

/** What sticks out of the head: robot side bolts, animal ears on top, or nothing. */
enum class RobotEars {
    /** Rounded bolts on both sides of the head: the original look. */
    BOLTS,

    /** Two pointed triangles on top of the head. */
    CAT,

    /** Two round ears on the top corners of the head. */
    BEAR,

    NONE
}

/** How many antennas the robot has; each one's tip glows (and grows with the voice level). */
enum class RobotAntenna {
    /** One straight antenna in the middle: the original look. */
    SINGLE,

    /** Two short antennas angled outwards, their tips pulsing out of step. */
    DOUBLE,

    NONE
}

/**
 * The looks the floating assistant robot can wear. The set deliberately spans ages:
 * soft, round, animal-like styles for young kids (SUNNY, BUBBLEGUM, PANDA, KITTY), bright
 * friendly ones for everyone (CLASSIC, SKY, MINT, ASTRO, RETRO), and a dark, understated
 * one for adults who'd rather not have a cartoon on their screen (NEON).
 *
 * Colors are plain ARGB ints rather than color resources because [RobotView] paints them
 * straight onto a Canvas from an overlay service, where there is no theme to resolve
 * against, and a style must look the same in light and dark mode anyway: it floats over
 * whatever app is open. Each style keeps the eyes light on a dark screen so the face
 * stays readable on any background.
 *
 * Persist a choice by [name], not [ordinal], so reordering or adding styles later doesn't
 * silently change what people picked.
 *
 * @property head fill of the head.
 * @property body shoulders, side bolts / animal ears, antenna sticks and square-head rivets.
 * @property screen the face screen the eyes and mouth are drawn on.
 * @property eye eyes and mouth.
 * @property accent the pulsing chest light.
 * @property antennaColor the glowing antenna tip(s).
 * @property headShape outline of the head.
 * @property ears what sticks out of the head.
 * @property antenna how many antennas.
 * @property cheeks whether to blush: two soft pink ovals under the eyes.
 */
enum class RobotStyle(
    val head: Int,
    val body: Int,
    val screen: Int,
    val eye: Int,
    val accent: Int,
    val antennaColor: Int,
    val headShape: RobotHeadShape,
    val ears: RobotEars,
    val antenna: RobotAntenna,
    val cheeks: Boolean,
) {
    /** The original purple robot. */
    CLASSIC(
        head = 0xFF5E5CE6.toInt(),
        body = 0xFF4A48C4.toInt(),
        screen = 0xFF1C1B3A.toInt(),
        eye = 0xFF64D2FF.toInt(),
        accent = 0xFF30D158.toInt(),
        antennaColor = 0xFFFF9F0A.toInt(),
        headShape = RobotHeadShape.ROUNDED,
        ears = RobotEars.BOLTS,
        antenna = RobotAntenna.SINGLE,
        cheeks = false,
    ),

    /** Friendly light blue with a round head. */
    SKY(
        head = 0xFF5AC8FA.toInt(),
        body = 0xFF2F8FD6.toInt(),
        screen = 0xFF0E2A44.toInt(),
        eye = 0xFFE6F7FF.toInt(),
        accent = 0xFFFFD60A.toInt(),
        antennaColor = 0xFFFF6B8A.toInt(),
        headShape = RobotHeadShape.ROUND,
        ears = RobotEars.BOLTS,
        antenna = RobotAntenna.SINGLE,
        cheeks = true,
    ),

    /** Fresh green with two antennas. */
    MINT(
        head = 0xFF3DDC97.toInt(),
        body = 0xFF1FA673.toInt(),
        screen = 0xFF0D2B22.toInt(),
        eye = 0xFFB8FFE0.toInt(),
        accent = 0xFF64D2FF.toInt(),
        antennaColor = 0xFFFFD60A.toInt(),
        headShape = RobotHeadShape.ROUNDED,
        ears = RobotEars.BOLTS,
        antenna = RobotAntenna.DOUBLE,
        cheeks = false,
    ),

    /** Warm yellow and orange, round and ear-less: the simplest, most kid-friendly face. */
    SUNNY(
        head = 0xFFFFC83D.toInt(),
        body = 0xFFFF9500.toInt(),
        screen = 0xFF3A2410.toInt(),
        eye = 0xFFFFF4D6.toInt(),
        accent = 0xFFFF6B6B.toInt(),
        antennaColor = 0xFFFF3B30.toInt(),
        headShape = RobotHeadShape.ROUND,
        ears = RobotEars.NONE,
        antenna = RobotAntenna.SINGLE,
        cheeks = true,
    ),

    /** Pink teddy-bear robot. */
    BUBBLEGUM(
        head = 0xFFFF8AC6.toInt(),
        body = 0xFFE0559E.toInt(),
        screen = 0xFF3A1230.toInt(),
        eye = 0xFFFFE3F3.toInt(),
        accent = 0xFFBF5AF2.toInt(),
        antennaColor = 0xFFFFD60A.toInt(),
        headShape = RobotHeadShape.ROUND,
        ears = RobotEars.BEAR,
        antenna = RobotAntenna.SINGLE,
        cheeks = true,
    ),

    /** White head with black ears and body; bamboo-green chest light. */
    PANDA(
        head = 0xFFF5F5F7.toInt(),
        body = 0xFF1C1C1E.toInt(),
        screen = 0xFF2A2A2E.toInt(),
        eye = 0xFFFFFFFF.toInt(),
        accent = 0xFF7ED957.toInt(),
        antennaColor = 0xFF7ED957.toInt(),
        headShape = RobotHeadShape.ROUND,
        ears = RobotEars.BEAR,
        antenna = RobotAntenna.NONE,
        cheeks = true,
    ),

    /** Orange cat with green cat-eyes. */
    KITTY(
        head = 0xFFFF9F45.toInt(),
        body = 0xFFD9731C.toInt(),
        screen = 0xFF2E1A0E.toInt(),
        eye = 0xFFB4FF6A.toInt(),
        accent = 0xFFFFD60A.toInt(),
        antennaColor = 0xFFFFD60A.toInt(),
        headShape = RobotHeadShape.ROUNDED,
        ears = RobotEars.CAT,
        antenna = RobotAntenna.NONE,
        cheeks = true,
    ),

    /** White astronaut helmet with a dark navy visor. */
    ASTRO(
        head = 0xFFF2F4F8.toInt(),
        body = 0xFFA9B2C3.toInt(),
        screen = 0xFF0B1A3A.toInt(),
        eye = 0xFF64D2FF.toInt(),
        accent = 0xFFFF9F0A.toInt(),
        antennaColor = 0xFFFF453A.toInt(),
        headShape = RobotHeadShape.HELMET,
        ears = RobotEars.NONE,
        antenna = RobotAntenna.SINGLE,
        cheeks = false,
    ),

    /** Grey tin-toy robot with a green phosphor screen. */
    RETRO(
        head = 0xFFA7B0BA.toInt(),
        body = 0xFF6B7480.toInt(),
        screen = 0xFF14231A.toInt(),
        eye = 0xFF7CFC5A.toInt(),
        accent = 0xFFFF453A.toInt(),
        antennaColor = 0xFFFF453A.toInt(),
        headShape = RobotHeadShape.SQUARE,
        ears = RobotEars.BOLTS,
        antenna = RobotAntenna.DOUBLE,
        cheeks = false,
    ),

    /** Near-black with neon cyan eyes and magenta lights: the grown-up look. */
    NEON(
        head = 0xFF22222E.toInt(),
        body = 0xFF121218.toInt(),
        screen = 0xFF050508.toInt(),
        eye = 0xFF00F0FF.toInt(),
        accent = 0xFFFF2BD6.toInt(),
        antennaColor = 0xFFFF2BD6.toInt(),
        headShape = RobotHeadShape.ROUNDED,
        ears = RobotEars.BOLTS,
        antenna = RobotAntenna.SINGLE,
        cheeks = false,
    );
}
