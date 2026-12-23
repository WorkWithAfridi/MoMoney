package com.workwithafridi.momoney.support

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner

/** Runs instrumented tests in [TestMoMoneyApplication], so a test can install its own graph. */
class MoMoneyTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader, className: String, context: Context): Application =
        super.newApplication(cl, TestMoMoneyApplication::class.java.name, context)
}
