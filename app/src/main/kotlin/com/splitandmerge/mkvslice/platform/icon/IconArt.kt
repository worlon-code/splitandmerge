// Written by scripts/icons/make_icons.py. Change that file, not this one.
package com.splitandmerge.mkvslice.platform.icon

import com.splitandmerge.mkvslice.R

// One row for each drawing and app design, in the order of IconDesign, AppLook and AppColor
private val drawings = arrayOf(
    intArrayOf(
        R.drawable.ic_film_classic_blue,
        R.drawable.ic_film_classic_teal,
        R.drawable.ic_film_classic_green,
        R.drawable.ic_film_classic_amber,
        R.drawable.ic_film_classic_orange,
        R.drawable.ic_film_classic_pink,
        R.drawable.ic_film_classic_purple,
        R.drawable.ic_film_classic_grey
    ),
    intArrayOf(
        R.drawable.ic_film_blocks_blue,
        R.drawable.ic_film_blocks_teal,
        R.drawable.ic_film_blocks_green,
        R.drawable.ic_film_blocks_amber,
        R.drawable.ic_film_blocks_orange,
        R.drawable.ic_film_blocks_pink,
        R.drawable.ic_film_blocks_purple,
        R.drawable.ic_film_blocks_grey
    ),
    intArrayOf(
        R.drawable.ic_cards_classic_blue,
        R.drawable.ic_cards_classic_teal,
        R.drawable.ic_cards_classic_green,
        R.drawable.ic_cards_classic_amber,
        R.drawable.ic_cards_classic_orange,
        R.drawable.ic_cards_classic_pink,
        R.drawable.ic_cards_classic_purple,
        R.drawable.ic_cards_classic_grey
    ),
    intArrayOf(
        R.drawable.ic_cards_blocks_blue,
        R.drawable.ic_cards_blocks_teal,
        R.drawable.ic_cards_blocks_green,
        R.drawable.ic_cards_blocks_amber,
        R.drawable.ic_cards_blocks_orange,
        R.drawable.ic_cards_blocks_pink,
        R.drawable.ic_cards_blocks_purple,
        R.drawable.ic_cards_blocks_grey
    )
)

private val splashes = arrayOf(
    intArrayOf(
        R.style.Theme_App_Splash_FilmClassicBlue,
        R.style.Theme_App_Splash_FilmClassicTeal,
        R.style.Theme_App_Splash_FilmClassicGreen,
        R.style.Theme_App_Splash_FilmClassicAmber,
        R.style.Theme_App_Splash_FilmClassicOrange,
        R.style.Theme_App_Splash_FilmClassicPink,
        R.style.Theme_App_Splash_FilmClassicPurple,
        R.style.Theme_App_Splash_FilmClassicGrey
    ),
    intArrayOf(
        R.style.Theme_App_Splash_FilmBlocksBlue,
        R.style.Theme_App_Splash_FilmBlocksTeal,
        R.style.Theme_App_Splash_FilmBlocksGreen,
        R.style.Theme_App_Splash_FilmBlocksAmber,
        R.style.Theme_App_Splash_FilmBlocksOrange,
        R.style.Theme_App_Splash_FilmBlocksPink,
        R.style.Theme_App_Splash_FilmBlocksPurple,
        R.style.Theme_App_Splash_FilmBlocksGrey
    ),
    intArrayOf(
        R.style.Theme_App_Splash_CardsClassicBlue,
        R.style.Theme_App_Splash_CardsClassicTeal,
        R.style.Theme_App_Splash_CardsClassicGreen,
        R.style.Theme_App_Splash_CardsClassicAmber,
        R.style.Theme_App_Splash_CardsClassicOrange,
        R.style.Theme_App_Splash_CardsClassicPink,
        R.style.Theme_App_Splash_CardsClassicPurple,
        R.style.Theme_App_Splash_CardsClassicGrey
    ),
    intArrayOf(
        R.style.Theme_App_Splash_CardsBlocksBlue,
        R.style.Theme_App_Splash_CardsBlocksTeal,
        R.style.Theme_App_Splash_CardsBlocksGreen,
        R.style.Theme_App_Splash_CardsBlocksAmber,
        R.style.Theme_App_Splash_CardsBlocksOrange,
        R.style.Theme_App_Splash_CardsBlocksPink,
        R.style.Theme_App_Splash_CardsBlocksPurple,
        R.style.Theme_App_Splash_CardsBlocksGrey
    )
)

private val LauncherIcon.row get() = design.ordinal * 2 + look.ordinal

/** The drawing without its ground, on the 108 x 108 canvas of an adaptive icon. */
val LauncherIcon.drawing: Int get() = drawings[row][color.ordinal]

val LauncherIcon.splashTheme: Int get() = splashes[row][color.ordinal]

/** What the drawing lies on, as 0xAARRGGBB. */
val LauncherIcon.ground: Long
    get() = if (look.ordinal == 0) 0xFF000000L or (color.seed.toLong() and 0xFFFFFFL) else 0xFF141518L
