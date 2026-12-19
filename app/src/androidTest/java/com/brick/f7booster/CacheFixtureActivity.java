package com.brick.f7booster;
/** Deliberately empty, no service, media, accounts or data. Launched only by CI. */
public final class CacheFixtureActivity extends android.app.Activity {
    @Override protected void onStop(){super.onStop();finish();}
}
