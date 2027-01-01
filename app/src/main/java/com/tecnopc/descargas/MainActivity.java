package com.tecnopc.descargas;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.media.ThumbnailUtils;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.webkit.*;
import android.webkit.CookieManager;
import android.widget.*;
import java.io.File;
import java.io.InputStream;
import java.net.*;
import java.util.Scanner;
import org.json.*;

public class MainActivity extends Activity {
    static final String API = "https://api.github.com/repos/luispccoloma-creator/TECNO-DESCARGAS-SIN-LIMITES/releases/latest";
    DownloadManager dm;
    EditText direccion;
    WebView web;
    LinearLayout lista, panel;
    ScrollView descargas, ajustes;
    SharedPreferences prefs;
    String ultimoCopiado = "";
    final Handler reloj = new Handler(Looper.getMainLooper());

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        prefs = getSharedPreferences("ajustes", MODE_PRIVATE);
        LinearLayout base = vertical();
        base.setFitsSystemWindows(true);
        base.setBackgroundResource(R.drawable.fondo);

        direccion = new EditText(this);
        direccion.setHint("Escribe o copia un enlace");
        direccion.setSingleLine();
        direccion.setImeOptions(EditorInfo.IME_ACTION_GO);
        direccion.setOnEditorActionListener((v, a, e) -> { abrir(); return true; });

        LinearLayout botones = new LinearLayout(this);
        boton(botones, "Ir", this::abrir);
        boton(botones, "Bajar", () -> {
            String u = direccion.getText().toString().trim();
            if (esEnlace(u)) bajar(u, null, null, null, null);
            else aviso("Enlace no válido");
        });
        boton(botones, "Web", () -> ver(true));
        boton(botones, "Lista", () -> ver(false));
        boton(botones, "Ajustes", () -> { web.setVisibility(View.GONE); descargas.setVisibility(View.GONE); ajustes.setVisibility(View.VISIBLE); });

        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView w, String url) { direccion.setText(url); }
        });
        web.setDownloadListener((url, agente, disposicion, mime, largo) -> {
            if (!esEnlace(url)) { aviso("Esta página usa un tipo de descarga que la app aún no admite"); return; }
            web.evaluateJavascript("(document.querySelector('meta[property=\"og:image\"]')||{}).content||''",
                r -> bajar(url, agente, disposicion, mime, r.replace("\"", "")));
        });
        web.loadUrl("https://www.google.com");

        lista = vertical();
        TextView titulo = new TextView(this);
        titulo.setText("Mis descargas");
        titulo.setTextSize(20);
        titulo.setPadding(20, 20, 20, 20);
        lista.addView(titulo);
        LinearLayout opciones = vertical();
        opciones.setPadding(30, 30, 30, 30);
        opcion(opciones, "Descargar solo con WiFi", "wifi");
        opcion(opciones, "Buscar actualización al abrir", "auto");
        boton(opciones, "Borrar historial y cookies del navegador", () -> {
            web.clearHistory();
            web.clearCache(true);
            CookieManager.getInstance().removeAllCookies(null);
            aviso("Datos del navegador borrados");
        });
        boton(opciones, "Buscar actualización (v" + BuildConfig.VERSION_NAME + ")", () -> { ver(false); new Thread(this::revisar).start(); });
        ajustes = new ScrollView(this);
        ajustes.addView(opciones);
        descargas = new ScrollView(this);
        descargas.addView(lista);

        base.addView(direccion);
        base.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        base.addView(descargas, new LinearLayout.LayoutParams(-1, 0, 1));
        base.addView(ajustes, new LinearLayout.LayoutParams(-1, 0, 1));
        base.addView(botones);
        setContentView(base);
        if (prefs.getBoolean("auto", false)) new Thread(this::revisar).start();
        ver(true);
    }

    LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    void boton(LinearLayout donde, String texto, Runnable accion) {
        Button b = new Button(this);
        b.setText(texto);
        b.setAllCaps(false);
        if (donde.getOrientation() == LinearLayout.HORIZONTAL) { b.setSingleLine(); b.setTextSize(13); b.setPadding(0, 0, 0, 0); }
        b.setOnClickListener(v -> accion.run());
        if (donde.getOrientation() == LinearLayout.HORIZONTAL) donde.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
        else donde.addView(b);
    }

    void opcion(LinearLayout donde, String texto, String clave) {
        Switch s = new Switch(this);
        s.setText(texto);
        s.setPadding(0, 30, 0, 30);
        s.setChecked(prefs.getBoolean(clave, false));
        s.setOnCheckedChangeListener((v, si) -> prefs.edit().putBoolean(clave, si).apply());
        donde.addView(s);
    }

    void ver(boolean navegador) {
        ajustes.setVisibility(View.GONE);
        web.setVisibility(navegador ? View.VISIBLE : View.GONE);
        descargas.setVisibility(navegador ? View.GONE : View.VISIBLE);
    }

    boolean esEnlace(String u) { return URLUtil.isHttpUrl(u) || URLUtil.isHttpsUrl(u); }

    void abrir() {
        String t = direccion.getText().toString().trim();
        web.loadUrl(esEnlace(t) ? t : "https://www.google.com/search?q=" + Uri.encode(t));
        ver(true);
    }

    @Override public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    // Android solo deja leer el portapapeles cuando la app está en pantalla
    @Override public void onWindowFocusChanged(boolean enfocada) {
        super.onWindowFocusChanged(enfocada);
        if (!enfocada) return;
        ClipData c = ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).getPrimaryClip();
        if (c == null || c.getItemCount() == 0) return;
        String t = String.valueOf(c.getItemAt(0).coerceToText(this)).trim();
        if (esEnlace(t) && !t.equals(ultimoCopiado)) {
            ultimoCopiado = t;
            direccion.setText(t);
            aviso("Enlace pegado. Toca Ir o Bajar");
        }
    }

    long encolar(String url, String nombre, String agente) {
        DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
        r.setTitle(nombre);
        String galleta = CookieManager.getInstance().getCookie(url);
        if (galleta != null) r.addRequestHeader("Cookie", galleta);
        if (agente != null) r.addRequestHeader("User-Agent", agente);
        r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        if (Build.VERSION.SDK_INT >= 29) r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, nombre);
        else r.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, nombre);
        if (prefs.getBoolean("wifi", false)) r.setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI);
        return dm.enqueue(r);
    }

    void bajar(String url, String agente, String disposicion, String mime, String portada) {
        String nombre = URLUtil.guessFileName(url, disposicion, mime);
        seguir(encolar(url, nombre, agente), nombre, portada, false);
        ver(false);
    }

    void seguir(long id, String nombre, String portada, boolean instalarAlFinal) {
        LinearLayout fila = new LinearLayout(this);
        fila.setPadding(20, 20, 20, 20);
        FrameLayout caratula = new FrameLayout(this);
        TextView dibujo = new TextView(this);
        String n = nombre.toLowerCase();
        dibujo.setText(n.matches(".*\\.(mp4|mkv|avi|webm)") ? "🎬" : n.matches(".*\\.(mp3|m4a|flac|wav)") ? "🎵"
            : n.matches(".*\\.(zip|rar|7z)") ? "🗜️" : n.endsWith(".apk") ? "📦" : "📄");
        dibujo.setTextSize(40);
        dibujo.setGravity(Gravity.CENTER);
        ImageView imagen = new ImageView(this);
        imagen.setScaleType(ImageView.ScaleType.CENTER_CROP);
        caratula.addView(dibujo, new FrameLayout.LayoutParams(-1, -1));
        caratula.addView(imagen, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout datos = vertical();
        datos.setPadding(20, 0, 0, 0);
        TextView texto = new TextView(this);
        ProgressBar barra = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        datos.addView(texto);
        datos.addView(barra, new LinearLayout.LayoutParams(-1, -2));
        fila.addView(caratula, new LinearLayout.LayoutParams(180, 180));
        fila.addView(datos, new LinearLayout.LayoutParams(0, -2, 1));
        lista.addView(fila, 1);

        if (portada != null && esEnlace(portada)) new Thread(() -> {
            try (InputStream in = new URL(portada).openStream()) {
                Bitmap bm = BitmapFactory.decodeStream(in);
                runOnUiThread(() -> imagen.setImageBitmap(bm));
            } catch (Exception e) { /* se queda el dibujo */ }
        }).start();

        reloj.post(new Runnable() {
            public void run() {
                try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(id))) {
                    if (!c.moveToFirst()) { texto.setText(nombre + "\nCancelada"); return; }
                    int estado = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                    long hecho = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                    long total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                    int por = total > 0 ? (int) (hecho * 100 / total) : 0;
                    barra.setProgress(por);
                    texto.setText(nombre + "\n" + (total > 0 ? por + "%  " : "") + hecho / 1048576 + " MB");
                    if (estado == DownloadManager.STATUS_SUCCESSFUL) {
                        barra.setProgress(100);
                        texto.setText(nombre + "\n100%  ✔ Completado");
                        miniatura(Uri.parse(c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))).getPath(), imagen);
                        if (instalarAlFinal) instalar(id);
                        return;
                    }
                    if (estado == DownloadManager.STATUS_FAILED) { texto.setText(nombre + "\n✖ Falló"); return; }
                }
                reloj.postDelayed(this, 500);
            }
        });
    }

    void miniatura(String ruta, ImageView imagen) {
        try {
            String n = ruta.toLowerCase();
            if (n.matches(".*\\.(jpg|jpeg|png|webp|gif)")) {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inSampleSize = 4;
                imagen.setImageBitmap(BitmapFactory.decodeFile(ruta, o));
            } else if (n.matches(".*\\.(mp4|mkv|avi|webm)")) {
                Bitmap bm = ThumbnailUtils.createVideoThumbnail(ruta, MediaStore.Video.Thumbnails.MINI_KIND);
                if (bm != null) imagen.setImageBitmap(bm);
            } else if (n.endsWith(".apk")) {
                PackageInfo p = getPackageManager().getPackageArchiveInfo(ruta, 0);
                p.applicationInfo.sourceDir = p.applicationInfo.publicSourceDir = ruta;
                Drawable d = p.applicationInfo.loadIcon(getPackageManager());
                imagen.setImageDrawable(d);
            }
        } catch (Exception e) { /* se queda el dibujo */ }
    }

    void revisar() {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(API).openConnection();
            String json;
            try (InputStream in = c.getInputStream(); Scanner s = new Scanner(in, "UTF-8")) {
                json = s.useDelimiter("\\A").next();
            }
            JSONObject rel = new JSONObject(json);
            int nueva = Integer.parseInt(rel.getString("tag_name").substring(1));
            String apk = rel.getJSONArray("assets").getJSONObject(0).getString("browser_download_url");
            runOnUiThread(() -> {
                if (nueva <= BuildConfig.VERSION_CODE) { aviso("Ya tienes la última versión"); return; }
                if (!getPackageManager().canRequestPackageInstalls()) {
                    aviso("Activa el permiso y vuelve a buscar la actualización");
                    startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                    return;
                }
                seguir(encolar(apk, "actualizacion-" + nueva + ".apk", null), "Actualización.apk", null, true);
            });
        } catch (Exception e) {
            runOnUiThread(() -> aviso("No se pudo buscar la actualización"));
        }
    }

    void instalar(long id) {
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(dm.getUriForDownloadedFile(id), "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(i);
    }

    void aviso(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }
}
