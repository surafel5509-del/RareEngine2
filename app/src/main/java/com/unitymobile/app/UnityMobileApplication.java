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

        com.unitymobile.engine.util.Log.setSink(new com.unitymobile.engine.util.Log.Sink() {
            @Override
            public void d(String tag, String message) {
                Log.d(TAG + "/" + tag, message);
            }

            @Override
            public void w(String tag, String message) {
                Log.w(TAG + "/" + tag, message);
            }

            @Override
            public void e(String tag, String message) {
                Log.e(TAG + "/" + tag, message);
            }
        });
        Log.d(TAG, com.unitymobile.engine.Engine.describe());
    }
}
