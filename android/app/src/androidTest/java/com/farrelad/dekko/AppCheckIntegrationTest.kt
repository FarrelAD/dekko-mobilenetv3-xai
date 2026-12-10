package com.farrelad.dekko

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.gms.tasks.Tasks
import com.google.firebase.appcheck.FirebaseAppCheck
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class AppCheckIntegrationTest {
    @Test
    fun debugProviderObtainsToken() {
        val result = Tasks.await(FirebaseAppCheck.getInstance().getAppCheckToken(true), 60, TimeUnit.SECONDS)
        assertTrue(result.token.isNotBlank())
    }
}
