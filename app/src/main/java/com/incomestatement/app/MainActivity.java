package com.incomestatement.app;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.view.View;
import android.view.Window;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int CREATE_PDF_REQUEST = 4107;
    private WebView webView;
    private byte[] pendingPdf;

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Window window = getWindow();
        window.setStatusBarColor(Color.rgb(245, 246, 242));
        window.setNavigationBarColor(Color.rgb(245, 246, 242));
        window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        webView = new WebView(this);
        webView.setBackgroundColor(Color.rgb(245, 246, 242));
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setAllowFileAccess(true);
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient());
        webView.addJavascriptInterface(new PdfBridge(), "AndroidPdf");
        setContentView(webView);
        if (state == null) webView.loadUrl("file:///android_asset/index.html"); else webView.restoreState(state);
    }

    private class PdfBridge {
        @JavascriptInterface public void downloadPdf(String data) {
            new Thread(() -> {
                try {
                    byte[] bytes = makePdf(new JSONObject(data));
                    runOnUiThread(() -> savePdf(bytes));
                } catch (Exception ex) {
                    runOnUiThread(() -> Toast.makeText(MainActivity.this, "PDF नहीं बन सकी। फिर से कोशिश करें।", Toast.LENGTH_LONG).show());
                }
            }, "create-tax-pdf").start();
        }
    }

    private static byte[] makePdf(JSONObject report) throws Exception {
        PdfDocument pdf = new PdfDocument();
        Page page = new Page(pdf, report.optString("title", "Income Tax Statement"), report.optString("date", ""));
        JSONArray sections = report.optJSONArray("sections");
        if (sections != null) for (int i = 0; i < sections.length(); i++) {
            JSONObject section = sections.getJSONObject(i);
            page.section(section.optString("title", ""), section.optJSONArray("rows"));
        }
        String footer = report.optString("footer", "");
        if (!footer.isEmpty()) page.text(footer, 36, 10, Color.rgb(101, 115, 107), 523);
        page.finish();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        pdf.writeTo(output); pdf.close();
        return output.toByteArray();
    }

    private static class Page {
        final PdfDocument pdf; final PdfDocument.Page page; final Canvas canvas; float y;
        Page(PdfDocument pdf, String title, String date) {
            this.pdf = pdf;
            page = pdf.startPage(new PdfDocument.PageInfo.Builder(595, 842, 1).create());
            canvas = page.getCanvas();
            y = 38; text(title, 36, 21, Color.rgb(23, 107, 76), 523); y += 34;
            if (!date.isEmpty()) { text(date, 36, 10, Color.rgb(101, 115, 107), 523); y += 24; }
        }
        void section(String heading, JSONArray rows) throws Exception {
            ensure(64); y += 10; text(heading, 36, 14, Color.rgb(29, 48, 41), 523, true); y += 23; header();
            if (rows == null) return;
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                String label = row.optString("label", ""), amount = row.optString("amount", "");
                boolean total = row.optBoolean("total", false);
                TextPaint lp = makePaint(11, total, Color.rgb(29, 48, 41)), ap = makePaint(11, total, Color.rgb(29, 48, 41));
                StaticLayout ll = layout(label, lp, 355), al = layout(amount, ap, 122, Layout.Alignment.ALIGN_OPPOSITE);
                int height = Math.max(28, Math.max(ll.getHeight(), al.getHeight()) + 12);
                ensure(height);
                Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG); bg.setColor(total ? Color.rgb(242, 248, 243) : Color.WHITE);
                canvas.drawRect(36, y, 559, y + height, bg);
                Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG); edge.setColor(Color.rgb(223, 229, 222)); edge.setStrokeWidth(.7f); edge.setStyle(Paint.Style.STROKE);
                canvas.drawRect(36, y, 559, y + height, edge); canvas.drawLine(420, y, 420, y + height, edge);
                draw(ll, 45, y + (height - ll.getHeight()) / 2f); draw(al, 429, y + (height - al.getHeight()) / 2f); y += height;
            }
        }
        void header() {
            Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG); fill.setColor(Color.rgb(237, 246, 240)); canvas.drawRect(36, y, 559, y + 30, fill);
            Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG); edge.setColor(Color.rgb(205, 218, 207)); edge.setStrokeWidth(.7f); edge.setStyle(Paint.Style.STROKE);
            canvas.drawRect(36, y, 559, y + 30, edge); canvas.drawLine(420, y, 420, y + 30, edge);
            text("विवरण / Description", 45, 10, Color.rgb(29, 48, 41), 365, true);
            text("रकम / Amount", 429, 10, Color.rgb(29, 48, 41), 122, true); y += 30;
        }
        void ensure(float height) { if (y + height > 798) y = 798 - height; }
        void text(String value, float x, float size, int color, int width) { text(value, x, size, color, width, false); }
        void text(String value, float x, float size, int color, int width, boolean bold) { StaticLayout l = layout(value, makePaint(size, bold, color), width); draw(l, x, y); y += l.getHeight() + 6; }
        void draw(StaticLayout l, float x, float top) { canvas.save(); canvas.translate(x, top); l.draw(canvas); canvas.restore(); }
        void finish() { pdf.finishPage(page); }
        static TextPaint makePaint(float size, boolean bold, int color) {
            TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            p.setColor(color); p.setTextSize(size); p.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL)); return p;
        }
        static StaticLayout layout(String value, TextPaint paint, int width) { return layout(value, paint, width, Layout.Alignment.ALIGN_NORMAL); }
        static StaticLayout layout(String value, TextPaint paint, int width, Layout.Alignment alignment) {
            return StaticLayout.Builder.obtain(value, 0, value.length(), paint, width)
                    .setAlignment(alignment).setIncludePad(false)
                    .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_LTR).build();
        }
    }

    private void savePdf(byte[] bytes) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            String name = "Income-Tax-Statement-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".pdf";
            ContentValues values = new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME, name);
            values.put(MediaStore.Downloads.MIME_TYPE, "application/pdf");
            values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            values.put(MediaStore.Downloads.IS_PENDING, 1);
            Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            try {
                if (uri == null) throw new IllegalStateException("Could not create download file");
                try (OutputStream out = getContentResolver().openOutputStream(uri)) { out.write(bytes); }
                ContentValues ready = new ContentValues(); ready.put(MediaStore.Downloads.IS_PENDING, 0);
                getContentResolver().update(uri, ready, null, null);
                Toast.makeText(this, "PDF डाउनलोड हो गई · Downloads फ़ोल्डर देखें", Toast.LENGTH_LONG).show();
            } catch (Exception ex) {
                if (uri != null) getContentResolver().delete(uri, null, null);
                Toast.makeText(this, "PDF सेव नहीं हो सकी। फिर से कोशिश करें।", Toast.LENGTH_LONG).show();
            }
        } else {
            pendingPdf = bytes;
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE); intent.setType("application/pdf");
            intent.putExtra(Intent.EXTRA_TITLE, "Income-Tax-Statement.pdf");
            startActivityForResult(intent, CREATE_PDF_REQUEST);
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != CREATE_PDF_REQUEST || result != RESULT_OK || data == null || pendingPdf == null) return;
        try (OutputStream out = getContentResolver().openOutputStream(data.getData())) {
            out.write(pendingPdf); Toast.makeText(this, "PDF सेव हो गई", Toast.LENGTH_LONG).show();
        } catch (Exception ex) { Toast.makeText(this, "PDF सेव नहीं हो सकी। फिर से कोशिश करें।", Toast.LENGTH_LONG).show(); }
        finally { pendingPdf = null; }
    }

    @Override public void onBackPressed() { if (webView != null && webView.canGoBack()) webView.goBack(); else super.onBackPressed(); }
    @Override protected void onSaveInstanceState(Bundle out) { if (webView != null) webView.saveState(out); super.onSaveInstanceState(out); }
    @Override protected void onDestroy() { if (webView != null) { webView.removeJavascriptInterface("AndroidPdf"); webView.destroy(); webView = null; } super.onDestroy(); }
}
