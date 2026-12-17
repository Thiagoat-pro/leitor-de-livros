package br.leitor.novels;
import android.app.Activity;
import android.content.*;
import android.graphics.Color;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.net.*;
import org.json.*;
public class MainActivity extends Activity {
  private WebView web;
  private File local() { return new File(getFilesDir(), "leitor.html"); }
  private SharedPreferences prefs() { return getSharedPreferences("leitor", MODE_PRIVATE); }
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    web = new WebView(this);
    web.setBackgroundColor(Color.rgb(17, 21, 25));
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setAllowFileAccess(true);
    s.setTextZoom(100);
    web.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView v, String url) { return !url.startsWith("file:"); }
    });
    web.addJavascriptInterface(new Ponte(), "App");
    setContentView(web);
    abrir();
    verificar(false);
  }
  private int embutida() { try { return Util.versao(Util.ler(getAssets().open("leitor.html"), 100000000)); } catch (IOException e) { return 0; } }
  private int salva() { try { return local().exists() ? Util.versao(Util.ler(new FileInputStream(local()), 100000000)) : 0; } catch (IOException e) { return 0; } }
  private void abrir() {
    web.loadUrl(salva() > embutida() ? Uri.fromFile(local()).toString() : "file:///android_asset/leitor.html");
  }
  private void aviso(final String t) {
    runOnUiThread(new Runnable() { public void run() { Toast.makeText(MainActivity.this, t, Toast.LENGTH_LONG).show(); } });
  }
  private void js(final String s) {
    runOnUiThread(new Runnable() { public void run() { web.evaluateJavascript(s, null); } });
  }
  private boolean lendo() { String u = web.getUrl(); return u != null && u.contains("#") && !u.endsWith("#estante"); }

  // ---- atualização automática
  private static final String FONTE = "https://raw.githubusercontent.com/Thiagoat-pro/leitor-de-livros/main/";
  private boolean buscando;
  private static byte[] baixar(String nome, int max) throws IOException {
    HttpURLConnection c = (HttpURLConnection) new URL(FONTE + nome + "?t=" + System.currentTimeMillis() / 60000).openConnection();
    c.setConnectTimeout(10000); c.setReadTimeout(20000); c.setUseCaches(false);
    try {
      if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
      return Util.ler(c.getInputStream(), max);
    } finally { c.disconnect(); }
  }
  private synchronized boolean ocupar(boolean v) { if (v && buscando) return false; buscando = v; return true; }
  private void verificar(final boolean pediu) {
    if (!ocupar(true)) return;
    new Thread() { public void run() {
      String fim = "Você já está com a versão mais nova.";
      try {
        JSONObject v = new JSONObject(new String(baixar("versao.json", 10000), "UTF-8"));
        int nova = v.getInt("conteudo");
        if (nova > Math.max(salva(), embutida())) {
          String chave = new String(Util.ler(getAssets().open("chave.txt"), 1000), "UTF-8");
          byte[] d = Util.decifrar(baixar("conteudo.enc", 60000000), chave);
          if (Util.versao(d) != nova) throw new IOException("versão");
          Util.gravar(local(), d);
          fim = "Novels atualizadas!";
          runOnUiThread(new Runnable() { public void run() {
            if (lendo()) aviso("Chegou atualização! Ela aparece quando você abrir o app de novo.");
            else { abrir(); aviso("Novels atualizadas!"); }
          } });
        }
        if (v.optInt("app") > getPackageManager().getPackageInfo(getPackageName(), 0).versionCode) {
          fim = "Há uma versão nova do app. Peça o APK na conversa.";
          aviso(fim);
        }
      } catch (Exception e) { fim = "Não consegui procurar agora. Confira a internet."; }
      finally { ocupar(false); }
      if (pediu) js("estado(" + JSONObject.quote(fim) + ")");
    } }.start();
  }

  // ---- abrir EPUB, TXT ou um Leitor de Novels.html
  private File livros() { return new File(getFilesDir(), "livros"); }
  private String nome(Uri u) {
    String n = null;
    try {
      Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
      if (c != null) try { if (c.moveToFirst()) n = c.getString(0); } finally { c.close(); }
    } catch (RuntimeException e) { }
    return n == null ? "Livro" : n;
  }
  @Override protected void onActivityResult(int req, int res, Intent i) {
    super.onActivityResult(req, res, i);
    if (req != 1 || res != RESULT_OK || i == null || i.getData() == null) return;
    final Uri u = i.getData();
    js("estado('Abrindo o arquivo...')");
    new Thread() { public void run() { importar(u); } }.start();
  }
  private void importar(Uri u) {
    File dir = null;
    String erro = "Não consegui abrir esse arquivo.";
    try {
      String nome = nome(u);
      BufferedInputStream in = new BufferedInputStream(getContentResolver().openInputStream(u));
      in.mark(8); int a = in.read(), b = in.read(); in.reset();
      String id = "l" + System.currentTimeMillis(), tipo;
      dir = new File(livros(), id);
      String baixo = nome.toLowerCase();
      if (a == 'P' && b == 'K') {
        erro = "Esse EPUB está com defeito.";
        dir.mkdirs(); Util.extrair(in, dir);
        if (!new File(dir, "META-INF/container.xml").exists()) { erro = "Só consigo abrir EPUB e TXT."; throw new IOException(); }
        if (Util.protegido(dir)) { erro = "Esse livro tem proteção (DRM) e só abre no app da loja."; throw new IOException(); }
        tipo = "epub";
      } else {
        byte[] d = Util.ler(in, 100000000);
        int nova = Util.versao(d);
        if (nova > 0) {
          if (nova <= Math.max(salva(), embutida())) { js("estado('Você já tem esta versão ou uma mais nova.')"); return; }
          Util.gravar(local(), d);
          runOnUiThread(new Runnable() { public void run() { abrir(); } });
          aviso("Novels atualizadas!");
          return;
        }
        if (!baixo.endsWith(".txt")) { erro = "Só consigo abrir EPUB e TXT."; throw new IOException(); }
        if (d.length > 20000000) { erro = "Esse TXT é grande demais."; throw new IOException(); }
        dir.mkdirs(); Util.gravar(new File(dir, "livro.txt"), Util.texto(d).getBytes("UTF-8"));
        tipo = "txt";
      }
      js("livroNovo(" + JSONObject.quote(id) + ",'" + tipo + "'," + JSONObject.quote(nome.replaceAll("(?i)\\.(epub|txt)$", "").replace('_', ' ')) + ")");
    } catch (Exception e) {
      if (dir != null) Util.apagar(dir);
      js("estado(" + JSONObject.quote(erro) + ")");
    }
  }
  @Override public void onBackPressed() {
    if (lendo()) web.evaluateJavascript("location.hash='estante'", null);
    else super.onBackPressed();
  }
  class Ponte {
    private String ultimo = "", cache = "";
    private File livro(String id) throws IOException { if (!id.matches("l\\d{1,20}")) throw new IOException(); return new File(livros(), id); }
    @JavascriptInterface public void verificar() { MainActivity.this.verificar(true); }
    @JavascriptInterface public String base(String id) { try { return Uri.fromFile(livro(id)).toString() + "/"; } catch (IOException e) { return ""; } }
    @JavascriptInterface public String texto(String id, String p) {
      try {
        String k = id + "/" + p;
        if (!k.equals(ultimo)) { cache = Util.texto(Util.ler(new FileInputStream(Util.dentro(livro(id), p)), 30000000)); ultimo = k; }
        return cache;
      } catch (IOException e) { return ""; }
    }
    @JavascriptInterface public void salvarLivro(String id, String meta) { try { Util.gravar(new File(livro(id), "leitor-meta.json"), meta.getBytes("UTF-8")); } catch (IOException e) { aviso("Não consegui guardar o livro."); } }
    @JavascriptInterface public void remover(String id) { try { Util.apagar(livro(id)); } catch (IOException e) { } }
    @JavascriptInterface public String livros() {
      JSONArray r = new JSONArray();
      File[] l = MainActivity.this.livros().listFiles();
      if (l != null) {
        java.util.Arrays.sort(l);
        for (File d : l) try { r.put(new JSONObject(new String(Util.ler(new FileInputStream(new File(d, "leitor-meta.json")), 20000000), "UTF-8"))); } catch (Exception e) { }
      }
      return r.toString();
    }
    @JavascriptInterface public String ler() { return prefs().getString("s", ""); }
    @JavascriptInterface public void gravar(String s) { prefs().edit().putString("s", s).apply(); }
    @JavascriptInterface public void importar() {
      runOnUiThread(new Runnable() { public void run() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("*/*");
        try { startActivityForResult(i, 1); } catch (ActivityNotFoundException e) { aviso("Nenhum app de arquivos encontrado."); }
      } });
    }
    @JavascriptInterface public void cor(final String c, final boolean claro) {
      runOnUiThread(new Runnable() { public void run() {
        try {
          int k = Color.parseColor(c);
          getWindow().setStatusBarColor(k);
          getWindow().setNavigationBarColor(claro ? Color.BLACK : k);
          web.setBackgroundColor(k);
          getWindow().getDecorView().setSystemUiVisibility(claro ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0);
        } catch (IllegalArgumentException e) { }
      } });
    }
  }
}
