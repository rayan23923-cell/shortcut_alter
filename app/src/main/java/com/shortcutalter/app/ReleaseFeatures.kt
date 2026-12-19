package com.shortcutalter.app

/**
 * Features a build can leave out for Google Play review.
 *
 * [SPECIAL_FGS]: the four "specialUse" foreground services (shake trigger, floating bubble,
 * headset-button trigger, sound effects for all apps). Their manifest entries live in
 * src/specialFgs and are merged only when this is true (always in debug, in release only with
 * -Pwamid.specialFgs=true), so every switch that starts one must check it first.
 */
object ReleaseFeatures {
    const val SPECIAL_FGS: Boolean = BuildConfig.SPECIAL_FGS
}
