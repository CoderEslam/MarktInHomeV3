package com.doubleclick.marktinhome.profile

import com.doubleclick.marktinhome.core.image.scaledDimensions
import kotlin.test.Test
import kotlin.test.assertEquals

class ImageScalingTest {
    @Test
    fun aSmallImageIsNotEnlarged() = assertEquals(800 to 600, scaledDimensions(800, 600))

    @Test
    fun aLandscapeImageIsScaledToTheLongestSide() = assertEquals(1600 to 1200, scaledDimensions(4000, 3000))

    @Test
    fun aPortraitImageIsScaledToTheLongestSide() = assertEquals(900 to 1600, scaledDimensions(2250, 4000))

    @Test
    fun aThinImageKeepsAtLeastOnePixel() = assertEquals(1600 to 1, scaledDimensions(100000, 10))
}
