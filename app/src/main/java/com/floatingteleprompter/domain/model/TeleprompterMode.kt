package com.floatingteleprompter.domain.model

/** How the teleprompter is shown. */
enum class TeleprompterMode {
    /** Over the camera app, to record with this phone. */
    FloatingWindow,

    /** On the whole screen of this phone, while another camera records. */
    FullScreen,
}
