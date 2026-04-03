package com.gullygram.app;

import android.os.Bundle;
import androidx.core.view.WindowCompat;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Edge-to-edge: WebView draws behind status bar, CSS env(safe-area-inset-top) gets real value
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
    }
}
