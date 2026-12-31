package com.tecnopc.descargas;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.webkit.URLUtil;
import android.widget.*;
import java.io.InputStream;
import java.net.*;
import java.util.Scanner;
import org.json.*;

public class MainActivity extends Activity {
    static final String API = "https://api.github.com/repos/luispccoloma-creator/TECNO-DESCARGAS-SIN-LIMITES/releases/latest";
    DownloadManager dm;
    LinearLayout lista;
    final Handler reloj = new Handler(Looper.getMainLooper());

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        LinearLayout base = new LinearLayout(this);
        base.setOrientation(LinearLayout.VERTICAL);
        base.setPadding(40, 40, 40, 40);
        EditText enlace = new EditText(this);
        enlace.setHint("Pega el enlace de descarga directa");
        Button bajar = new Button(this);
        bajar.setText("Descargar");
        Button actualizar = new Button(this);
        actualizar.setText("Buscar actualización (v" + BuildConfig.VERSION_NAME + ")");
        lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(lista);
        base.addView(enlace);
        base.addView(bajar);
        base.addView(actualizar);
        base.addView(scroll);
        setContentView(base);

        bajar.setOnClickListener(v -> {
            String url = enlace.getText().toString().trim();
            if (!URLUtil.isHttpUrl(url) && !URLUtil.isHttpsUrl(url)) { aviso("Enlace no válido"); return; }
            String nombre = URLUtil.guessFileName(url, null, null);
            seguir(descargar(url, nombre), nombre, false);
            enlace.setText("");
        });
        actualizar.setOnClickListener(v -> new Thread(this::revisar).start());
    }

    long descargar(String url, String nombre) {
        DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
        r.setTitle(nombre);
        r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        r.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, nombre);
        return dm.enqueue(r);
    }

    void seguir(long id, String nombre, boolean instalarAlFinal) {
        TextView texto = new TextView(this);
        ProgressBar barra = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        lista.addView(texto);
        lista.addView(barra);
        reloj.post(new Runnable() {
            public void run() {
                try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(id))) {
                    if (!c.moveToFirst()) return;
                    int estado = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                    long hecho = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                    long total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                    if (total > 0) barra.setProgress((int) (hecho * 100 / total));
                    texto.setText(nombre + "  " + hecho / 1048576 + " MB");
                    if (estado == DownloadManager.STATUS_SUCCESSFUL) {
                        texto.setText(nombre + "  ✔ Completado");
                        if (instalarAlFinal) instalar(id);
                        return;
                    }
                    if (estado == DownloadManager.STATUS_FAILED) { texto.setText(nombre + "  ✖ Falló"); return; }
                }
                reloj.postDelayed(this, 500);
            }
        });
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
                seguir(descargar(apk, "actualizacion-" + nueva + ".apk"), "Actualización", true);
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
