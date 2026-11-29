
package si.martinek.screentime;

import android.app.Activity;
import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Process;
import android.provider.Settings;
import android.graphics.Color;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.net.Uri;
import android.content.pm.PackageManager;
import android.content.pm.ApplicationInfo;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Calendar;
import java.util.Map;

public class MainActivity extends Activity {

    private WebView webView;

    private final String WEBSITE =
        "https://martinek.neocities.org/screentime";

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);

        getWindow().setStatusBarColor(
            Color.parseColor("#11110f")
        );

        getWindow().setNavigationBarColor(
            Color.parseColor("#11110f")
        );

        webView = new WebView(this);

        webView.setBackgroundColor(
            Color.parseColor("#11110f")
        );

        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setAllowFileAccess(false);
        webView.getSettings().setAllowContentAccess(false);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(
                WebView view,
                WebResourceRequest request
            ) {
                Uri url = request.getUrl();

                return !(
                    "https".equals(url.getScheme()) &&
                    "martinek.neocities.org".equals(url.getHost())
                );
            }
        });

        webView.addJavascriptInterface(
            new AndroidBridge(),
            "AndroidScreenTime"
        );

        setContentView(webView);
        webView.loadUrl(WEBSITE);

        if (!hasUsageAccess()) {
            startActivity(new Intent(
                Settings.ACTION_USAGE_ACCESS_SETTINGS
            ));
        }
    }

    private boolean hasUsageAccess() {
        AppOpsManager manager =
            (AppOpsManager) getSystemService(
                Context.APP_OPS_SERVICE
            );

        return manager.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            getPackageName()
        ) == AppOpsManager.MODE_ALLOWED;
    }

    public class AndroidBridge {

        @JavascriptInterface
        public boolean isConnected() {
            return hasUsageAccess();
        }

        @JavascriptInterface
        public void connect() {
            runOnUiThread(() ->
                startActivity(new Intent(
                    Settings.ACTION_USAGE_ACCESS_SETTINGS
                ))
            );
        }

        @JavascriptInterface
        public String getUsage() {

            JSONArray result = new JSONArray();

            if (!hasUsageAccess()) {
                return result.toString();
            }

            Calendar calendar =
                Calendar.getInstance();

            calendar.set(Calendar.HOUR_OF_DAY, 0);
            calendar.set(Calendar.MINUTE, 0);
            calendar.set(Calendar.SECOND, 0);
            calendar.set(Calendar.MILLISECOND, 0);

            UsageStatsManager manager =
                (UsageStatsManager) getSystemService(
                    Context.USAGE_STATS_SERVICE
                );

            Map<String, UsageStats> stats =
                manager.queryAndAggregateUsageStats(
                    calendar.getTimeInMillis(),
                    System.currentTimeMillis()
                );

            PackageManager pm = getPackageManager();

            for (UsageStats item : stats.values()) {

                if (item.getTotalTimeInForeground() <= 0)
                    continue;

                try {
                    ApplicationInfo info =
                        pm.getApplicationInfo(
                            item.getPackageName(), 0
                        );

                    JSONObject app = new JSONObject();

                    app.put(
                        "name",
                        pm.getApplicationLabel(info).toString()
                    );

                    app.put(
                        "package",
                        item.getPackageName()
                    );

                    app.put(
                        "seconds",
                        item.getTotalTimeInForeground() / 1000
                    );

                    result.put(app);

                } catch (Exception ignored) {}
            }

            return result.toString();
        }
    }
}
