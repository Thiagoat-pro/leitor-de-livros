package br.leitor.novels;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.regex.*;
import java.util.zip.*;
import javax.crypto.Cipher;
import javax.crypto.spec.*;
/** Partes sem dependência do Android, para poderem ser testadas no computador. */
class Util {
  static final String UTF8 = "UTF-8";
  static int versao(byte[] d) throws IOException {
    Matcher m = Pattern.compile("name=\"leitor-versao\" content=\"(\\d{1,8})\"").matcher(new String(d, 0, Math.min(d.length, 4000), UTF8));
    return m.find() ? Integer.parseInt(m.group(1)) : 0;
  }
  static byte[] ler(InputStream in, int max) throws IOException {
    try {
      ByteArrayOutputStream o = new ByteArrayOutputStream();
      byte[] b = new byte[16384]; int n;
      while ((n = in.read(b)) > 0) { if (o.size() + n > max) throw new IOException("grande demais"); o.write(b, 0, n); }
      return o.toByteArray();
    } finally { in.close(); }
  }
  static void gravar(File f, byte[] d) throws IOException {
    File t = new File(f.getPath() + ".tmp");
    FileOutputStream o = new FileOutputStream(t);
    try { o.write(d); } finally { o.close(); }
    if (!t.renameTo(f)) throw new IOException("renomear");
  }
  static byte[] decifrar(byte[] d, String hex) throws Exception {
    hex = hex.trim();
    byte[] k = new byte[hex.length() / 2];
    for (int i = 0; i < k.length; i++) k[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
    Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
    c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(k, "AES"), new GCMParameterSpec(128, d, 0, 12));
    return ler(new GZIPInputStream(new ByteArrayInputStream(c.doFinal(d, 12, d.length - 12))), 100000000);
  }
  /** Extrai um EPUB, recusando caminhos que saiam da pasta. */
  static void extrair(InputStream in, File dir) throws IOException {
    String raiz = dir.getCanonicalPath() + File.separator;
    ZipInputStream z = new ZipInputStream(in);
    try {
      ZipEntry e; long total = 0; int qtd = 0; byte[] b = new byte[16384]; int n;
      while ((e = z.getNextEntry()) != null) {
        File f = new File(dir, e.getName());
        if (!(f.getCanonicalPath() + File.separator).startsWith(raiz) || ++qtd > 20000) throw new IOException("zip inválido");
        if (e.isDirectory()) { f.mkdirs(); continue; }
        f.getParentFile().mkdirs();
        FileOutputStream o = new FileOutputStream(f);
        try { while ((n = z.read(b)) > 0) { total += n; if (total > 500000000L) throw new IOException("grande demais"); o.write(b, 0, n); } } finally { o.close(); }
      }
      if (qtd == 0) throw new IOException("vazio");
    } finally { z.close(); }
  }
  static boolean protegido(File dir) throws IOException {
    File f = new File(dir, "META-INF/encryption.xml");
    if (!f.exists()) return false;
    Matcher m = Pattern.compile("EncryptionMethod[^>]*Algorithm=[\"']([^\"']+)").matcher(new String(ler(new FileInputStream(f), 5000000), UTF8));
    while (m.find()) if (m.group(1).indexOf("xmlenc") >= 0) return true;
    return new File(dir, "META-INF/rights.xml").exists();
  }
  static String texto(byte[] d) throws IOException {
    if (d.length > 1 && (d[0] & 255) == 255 && (d[1] & 255) == 254) return new String(d, 2, d.length - 2, "UTF-16LE");
    if (d.length > 1 && (d[0] & 255) == 254 && (d[1] & 255) == 255) return new String(d, 2, d.length - 2, "UTF-16BE");
    String s;
    try { s = Charset.forName(UTF8).newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(d)).toString(); }
    catch (CharacterCodingException e) { s = new String(d, "windows-1252"); }
    if (s.startsWith("\uFEFF")) s = s.substring(1);
    return s.replace("\r\n", "\n").replace('\r', '\n');
  }
  static File dentro(File dir, String p) throws IOException {
    File f = new File(dir, p);
    if (!f.getCanonicalPath().startsWith(dir.getCanonicalPath() + File.separator)) throw new IOException("caminho");
    return f;
  }
  static void apagar(File f) {
    File[] l = f.listFiles();
    if (l != null) for (File x : l) apagar(x);
    f.delete();
  }
}
