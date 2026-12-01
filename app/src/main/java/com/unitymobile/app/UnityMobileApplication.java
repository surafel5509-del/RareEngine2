package com.unitymobile.app;

import android.app.Application;
import android.util.Log;

/**
 * Application entry point. Installs the global crash handler and routes engine-core
 * logging ({@code com.unitymobile.engine.util.Log}) into logcat.
 */
public final class UnityMobileApplication extends Application {

    private static final String TAG = "UnityMobile";

    @Override
    public void onCreate() {
        super.onCreate();
        CrashHandler.getInstance().registerGlobal(this);
        CrashHandler.getInstance().registerPart(this);

        com.unitymobile.app.util.InMemoryLog.install();
        Log.d(TAG, com.unitymobile.engine.Engine.describe());
    }
}
