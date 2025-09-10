package com.urbanxtech.roadmanagerroadsurfaceconditionsurvey

import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider.*
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.contrib.RecyclerViewActions.*
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.*


@RunWith(AndroidJUnit4::class)
class VideoRecAndCheckActivityTest {

    @Test
    fun video_record_check_basicViewsDisplayed() {
        val activityScenario = ActivityScenario.launch(VideoRecordAndCheckActivity::class.java)

        onView(withId(R.id.videoRecordBtn))
            .check(matches(isDisplayed()))

        onView(withId(R.id.videoCheckBtn))
            .check(matches(isDisplayed()))

        onView(withId(R.id.startRecordBtn))
            .check(matches(isDisplayed()))

        onView(withId(R.id.previewSurfaceView))
            .check(matches(isDisplayed()))

        Thread.sleep(1000)

        onView(withId(R.id.videoCheckBtn))
            .perform(click())

        onView(withId(R.id.progressBar))
            .check(matches(isDisplayed()))

        // wait for sdcard storage calculate
        Thread.sleep(3000)

        onView(withId(R.id.recyclerView))
            .check(matches(isDisplayed()))

        onView(withId(R.id.titleInfoTextView))
            .check(matches(isDisplayed()))

        onView(withId(R.id.freeSpaceTextView))
            .check(matches(isDisplayed()))

        onView(withId(R.id.totalSpaceTextView))
            .check(matches(isDisplayed()))

        onView(withId(R.id.appVersion))
            .check(matches(isDisplayed()))
            .check(matches(withText("バージョン: " + BuildConfig.VERSION_NAME)))

        activityScenario.close()
    }
}