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
class MainActivityTest {

    @Test
    fun login_basicViewsDisplayed() {
        val activityScenario = ActivityScenario.launch(MainActivity::class.java)

        onView(withId(R.id.username))
            .check(matches(isDisplayed()))

        onView(withId(R.id.password))
            .check(matches(isDisplayed()))

        onView(withId(R.id.login_button))
            .check(matches(isDisplayed()))

        onView(withId(R.id.imageView))
            .check(matches(isDisplayed()))

        onView(withId(R.id.login_text))
            .check(matches(isDisplayed()))

        onView(withId(R.id.app_version_text))
            .check(matches(isDisplayed()))
            .check(matches(withText("v" + BuildConfig.VERSION_NAME)))

        activityScenario.close()
    }
}