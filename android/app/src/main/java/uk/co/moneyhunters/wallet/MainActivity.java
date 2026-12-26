package uk.co.moneyhunters.wallet;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.webkit.GeolocationPermissions;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;
import org.json.JSONTokener;
import java.util.ArrayList;

/** Shows the live web app and copies its "best card" answers for the alert service. */
public class MainActivity extends Activity {
    private static final String HOST = "panzadeferr.github.io";
    private static final String URL = "https://" + HOST + "/Smart-wallet/";
    private WebView web;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(7, 20, 40));
        root.setFitsSystemWindows(true);
        LinearLayout bar = new LinearLayout(this);
        bar.addView(button("Alerts on", () -> start(false)), new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(button("Off", () -> { stopService(new Intent(this, ShopService.class)); say("Alerts are off"); }), new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(button("Test alert", () -> start(true)), new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(bar);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setGeolocationEnabled(true);
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                cb.invoke(origin, origin.contains(HOST) && located(), false);
            }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if (HOST.equals(r.getUrl().getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl())); } catch (Exception ignored) { }
                return true;
            }
            @Override public void onPageFinished(WebView v, String url) { sync(null); }
        });
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        web.loadUrl(URL);
        ask();
    }

    @Override protected void onPause() { sync(null); super.onPause(); }
    @Override public void onBackPressed() { if (web.canGoBack()) web.goBack(); else super.onBackPressed(); }

    private Button button(String text, Runnable r) {
        Button x = new Button(this);
        x.setText(text);
        x.setAllCaps(false);
        x.setOnClickListener(v -> r.run());
        return x;
    }
    private void say(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    private boolean has(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }
    private boolean located() { return has(Manifest.permission.ACCESS_FINE_LOCATION); }

    private void ask() {
        ArrayList<String> p = new ArrayList<>();
        if (!located()) { p.add(Manifest.permission.ACCESS_FINE_LOCATION); p.add(Manifest.permission.ACCESS_COARSE_LOCATION); }
        if (Build.VERSION.SDK_INT >= 33 && !has(Manifest.permission.POST_NOTIFICATIONS)) p.add(Manifest.permission.POST_NOTIFICATIONS);
        if (!p.isEmpty()) requestPermissions(p.toArray(new String[0]), 1);
    }

    /** Ask the web app for its answers, so card rules live in one place only. */
    private void sync(Runnable then) {
        String url = web.getUrl();
        if (url == null || !url.startsWith(URL)) { if (then != null) say("Wait for the app to load"); return; }
        web.evaluateJavascript(SCRIPT, value -> {
            boolean ok = false;
            try {
                Object s = new JSONTokener(value).nextValue();
                if (s instanceof String) { getSharedPreferences("w", 0).edit().putString("table", (String) s).apply(); ok = true; }
            } catch (Exception ignored) { }
            if (then != null) { if (ok) then.run(); else say("First choose your cards in the app below"); }
        });
    }

    private void start(boolean test) {
        if (!located()) { ask(); say("Allow precise location first"); return; }
        sync(() -> {
            Intent i = new Intent(this, ShopService.class).putExtra("test", test);
            startForegroundService(i);
            say(test ? "Looking for the nearest shop…" : "Alerts are on");
        });
    }

    static final String SCRIPT =
        "(function(){try{if(!S.setup)return null;"
      + "var pick=function(cat,shop){var q={cat:cat,amt:40,abroad:false,amex:true,shop:shop},R=rank(q),w=R[0];if(!w)return null;"
      + "var t='Use '+C[w.id].name+': '+gbp(w.net)+' back on £40.';"
      + "if(AMEX.includes(w.id)){var n=rank(Object.assign({},q,{amex:false}))[0];if(n)t+=' No Amex? '+C[n.id].name+'.'}"
      + "var m=R.filter(function(r){return r.todo}).sort(function(a,b){return b.todo.x-a.todo.x})[0];"
      + "if(m)t+=' Offer: activate '+gbp(m.todo.x)+' on '+C[m.id].name+' first.';"
      + "var e=extrasFor(cat).slice(0,3).map(function(k){return EX[k][0]});if(e.length)t+=' Also check: '+e.join(', ')+'.';return t};"
      + "var out={cats:{},offers:{}};CATS.forEach(function(c){out.cats[c]=pick(c,'')});"
      + "S.offers.forEach(function(o){if(o.end&&o.end<iso())return;var k=o.shop.trim().toLowerCase();out.offers[k]={};CATS.forEach(function(c){out.offers[k][c]=pick(c,o.shop)})});"
      + "return JSON.stringify(out)}catch(e){return null}})()";
}
