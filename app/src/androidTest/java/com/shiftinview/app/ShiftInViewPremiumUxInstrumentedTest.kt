package com.shiftinview.app

import android.graphics.Color
import android.widget.EditText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShiftInViewPremiumUxInstrumentedTest {
    @Test
    fun freshFeedDetailDefaultsToMinimalAndPersistsChoice() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.getSharedPreferences("shiftinview_appearance", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        assertEquals(ShiftInViewAppearance.FeedDetail.MINIMAL, ShiftInViewAppearance.feedDetail(context))
        ShiftInViewAppearance.setFeedDetail(context, ShiftInViewAppearance.FeedDetail.RICH)
        assertEquals(ShiftInViewAppearance.FeedDetail.RICH, ShiftInViewAppearance.feedDetail(context))
    }

    @Test
    fun closestSearchGivesTypoAUsefulButSubExactScore() {
        val score = ShiftInViewSearchPolicy.similarityScore(
            title = "Humanoid robotics deployment update",
            eventType = "research",
            topics = listOf("Robotics"),
            entities = listOf("FieldBot"),
            sourceNames = listOf("Robotics Lab"),
            query = "robotcs",
        )
        assertTrue(score > 0.0)
        assertTrue(score < 1.0)
    }

    @Test
    fun commentEvaluationStartsNeutralInsteadOfOneVoteLookingCertain() {
        assertEquals(60, ShiftInViewCommentEvaluationPolicy.helpfulPercent(mapOf("useful" to 1L, "not_useful" to 0L)))
        assertEquals(40, ShiftInViewCommentEvaluationPolicy.helpfulPercent(mapOf("useful" to 0L, "not_useful" to 1L)))
    }

    @Test
    fun smallScreensAndLargeFontsUseAdaptiveLayoutInsteadOfShrinkingText() {
        assertEquals(10, ShiftInViewDeviceQaPolicy.screenHorizontalPaddingDp(300, 1.0f))
        assertEquals(12, ShiftInViewDeviceQaPolicy.screenHorizontalPaddingDp(360, 1.6f))
        assertEquals(1, ShiftInViewDeviceQaPolicy.onboardingColumns(320, 1.0f))
        assertEquals(1, ShiftInViewDeviceQaPolicy.onboardingColumns(411, 1.5f))
        assertEquals(2, ShiftInViewDeviceQaPolicy.onboardingColumns(411, 1.0f))
    }

    @Test
    fun widgetAdaptsToItsActualHeight() {
        assertEquals(1, ShiftInViewDeviceQaPolicy.widgetItemCount(100))
        assertEquals(2, ShiftInViewDeviceQaPolicy.widgetItemCount(140))
        assertEquals(3, ShiftInViewDeviceQaPolicy.widgetItemCount(180))
        assertTrue(ShiftInViewDeviceQaPolicy.widgetCompactHeader(190, 1.0f))
        assertTrue(ShiftInViewDeviceQaPolicy.widgetCompactHeader(260, 1.5f))
    }

    @Test
    fun editorialLightAndDarkPalettesMeetReadableBodyTextContrast() {
        assertTrue(ShiftInViewDeviceQaPolicy.contrastRatio(Color.rgb(19, 25, 34), Color.rgb(247, 249, 252)) >= 4.5)
        assertTrue(ShiftInViewDeviceQaPolicy.contrastRatio(Color.rgb(91, 102, 118), Color.rgb(247, 249, 252)) >= 4.5)
        assertTrue(ShiftInViewDeviceQaPolicy.contrastRatio(Color.rgb(242, 245, 249), Color.rgb(14, 17, 22)) >= 4.5)
        assertTrue(ShiftInViewDeviceQaPolicy.contrastRatio(Color.rgb(166, 176, 190), Color.rgb(14, 17, 22)) >= 4.5)
        assertTrue(ShiftInViewDeviceQaPolicy.contrastRatio(Color.WHITE, Color.rgb(48, 88, 214)) >= 4.5)
    }

    @Test
    fun keyboardAndTalkBackPreparationAddsReachableEditorMetadata() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val input = EditText(context).apply { hint = "Search ShiftInView"; maxLines = 1 }
        ShiftInViewDeviceQa.applyAccessibility(input)
        assertTrue(input.minimumHeight >= (48 * context.resources.displayMetrics.density).toInt())
        assertEquals("Search ShiftInView", input.contentDescription)
        assertTrue(input.imeOptions and android.view.inputmethod.EditorInfo.IME_ACTION_DONE != 0)
    }

    @Test
    fun notificationSpecificTargetsWinOverGenericClusterContext() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val forecast = ShiftInViewNotificationRouter.intentFor(context, mapOf("forecastId" to "f1", "clusterId" to "c1"))
        assertEquals(ShiftInViewQualityDashboardActivity::class.java.name, forecast.component?.className)

        val room = ShiftInViewNotificationRouter.intentFor(context, mapOf("roomId" to "q1", "clusterId" to "c1"))
        assertEquals(ShiftInViewWatchQuestionActivity::class.java.name, room.component?.className)

        val research = ShiftInViewNotificationRouter.intentFor(context, mapOf(
            "systemKind" to "research_room_update", "researchRoomId" to "r1", "clusterId" to "c1"
        ))
        assertEquals(ShiftInViewResearchRoomActivity::class.java.name, research.component?.className)

        val postComment = ShiftInViewNotificationRouter.intentFor(context, mapOf(
            "mentionContext" to "post_comment", "shareId" to "s1", "clusterId" to "c1", "commentId" to "m1"
        ))
        assertEquals(ShiftInViewPostDiscussionActivity::class.java.name, postComment.component?.className)
    }
}
