package co.letrasdiferentes.android;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.*;
import android.widget.FrameLayout;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class MainActivity extends ComponentActivity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final String HOME = "https://" + HOST + "/";
    private static final String SITE = "https://letrasdiferentes.co";
    private static final String FONT_CSS = "https://fonts.googleapis.com/css2?family=Allura&family=Caveat:wght@400..700&family=Caveat+Brush&family=Dancing+Script:wght@400..700&family=Great+Vibes&family=Pacifico&family=Patrick+Hand&family=Sacramento&family=Satisfy&display=swap";
    private static final int PICK_FILE = 100, SAVE_FILE = 101, SPEECH = 102;
    private WebView web;
    private ExportStore exports;
    private ValueCallback<Uri[]> fileCallback;
    private final ArrayDeque<String> saves = new ArrayDeque<>();
    private String saving;
    private boolean speechOpen;
    private volatile boolean trusted;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        exports = new ExportStore(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(10,10,14));
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(10,10,14));
        root.addView(web, new FrameLayout.LayoutParams(-1,-1));
        setContentView(root);

        // Android 15+ enforces edge-to-edge for newer targets.
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((view,insets)->{
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                android.graphics.Insets ime = insets.getInsets(WindowInsets.Type.ime());
                view.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,ime.bottom));
                return insets;
            });
            root.requestApplyInsets();
        }
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true); // Only user-chosen document URIs, not file:// paths.
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSupportMultipleWindows(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setSafeBrowsingEnabled(true);
        s.setUserAgentString(s.getUserAgentString() + " LetrasDiferentesAndroid/1.0");
        CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.addJavascriptInterface(new Bridge(),"LDNative");
        web.setWebViewClient(new LocalClient());
        web.setWebChromeClient(new ChromeClient());
        web.setDownloadListener((url,userAgent,contentDisposition,mimetype,contentLength)->toast("Use o botão Salvar para exportar o arquivo."));
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { handleBack(); }
        });
        if (saved == null || web.restoreState(saved)==null) web.loadUrl(HOME);
    }

    static boolean local(Uri u) { return u != null && "https".equals(u.getScheme()) && HOST.equals(u.getHost()) && (u.getPort()==-1 || u.getPort()==443); }
    static boolean localPage(Uri u) {
        if (!local(u)) return false;
        String p = u.getPath();
        return p == null || p.isEmpty() || Arrays.asList("/", "/index.html", "/mx/", "/mx/index.html", "/us/", "/us/index.html",
            "/sobre/", "/sobre/index.html", "/privacidade/", "/privacidade/index.html", "/privacy-app/", "/privacy-app/index.html", "/assets/fonts/index.html").contains(p) ||
            p.matches("/assets/fonts/(allura|caveat|caveatbrush|dancingscript|greatvibes|pacifico|patrickhand|sacramento|satisfy)/LICENSE[.]txt");
    }

    private class LocalClient extends WebViewClient {
        @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            if (!request.isForMainFrame()) return true;
            if (localPage(uri)) return false;
            if (local(uri)) {
                String path = uri.getEncodedPath();
                if (path != null && path.startsWith("/us/library/")) openExternal(SITE + path);
                else toast("Página não disponível no aplicativo.");
                return true;
            }
            openExternal(uri.toString());
            return true;
        }
        @Override public void onPageStarted(WebView view,String url,android.graphics.Bitmap icon) {
            trusted=localPage(Uri.parse(url));
            if (!trusted) view.stopLoading();
        }
        @Override public WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest request) {
            Uri uri = request.getUrl();
            if (!"GET".equals(request.getMethod())) return deny();
            if (local(uri)) return asset(uri);
            // All runtime content is packaged. External links and voice use explicit Android intents.
            return deny();
        }
        @Override public void onReceivedError(WebView view,WebResourceRequest request,WebResourceError error) {
            if (request.isForMainFrame()) toast("Não foi possível carregar esta página.");
        }
    }

    private WebResourceResponse asset(Uri uri) {
        String path = uri.getPath();
        if (path == null || !path.startsWith("/") || path.contains("..") || path.contains("\\") || path.indexOf(0)>=0) return deny();
        if (path.endsWith("/")) path += "index.html";
        String file = path.substring(1);
        // App package contains only the three tool locales, local resources and project information.
        if (!(file.equals("index.html") || file.equals("localizacao-ptbr.js") || file.equals("favicon.svg") ||
              file.equals("android-bridge.js") || file.startsWith("assets/") ||
              file.equals("us/index.html") || file.equals("mx/index.html") || file.equals("sobre/index.html") ||
              file.equals("privacidade/index.html") || file.equals("privacy-app/index.html"))) return deny();
        try {
            String mime = file.endsWith(".html")?"text/html":file.endsWith(".js")?"text/javascript":
                file.endsWith(".css")?"text/css":file.endsWith(".svg")?"image/svg+xml":
                file.endsWith(".webp")?"image/webp":file.endsWith(".png")?"image/png":
                file.endsWith(".ttf")?"font/ttf":file.endsWith(".txt")?"text/plain":"application/octet-stream";
            Map<String,String> headers = new HashMap<>();
            headers.put("X-Content-Type-Options","nosniff");
            if (file.endsWith(".html")) headers.put("Content-Security-Policy",
                "default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; " +
                "img-src 'self' data: blob:; font-src 'self' data:; connect-src 'self' data: blob:; "+
                "object-src 'none'; frame-src 'none'; base-uri 'none'; form-action 'none'");
            String encoding = (mime.startsWith("text/") || mime.endsWith("svg+xml")) ? "UTF-8" : null;
            InputStream data = getAssets().open(file);
            if (file.equals("index.html") || file.equals("mx/index.html") || file.equals("us/index.html")) {
                // App-only adjustment: preserve the frozen source HTML; use bundled fonts instead of contacting Google.
                try (InputStream in = data; ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
                    byte[] chunk = new byte[32768]; int count;
                    while ((count = in.read(chunk)) != -1) buffer.write(chunk, 0, count);
                    String html = new String(buffer.toByteArray(), StandardCharsets.UTF_8)
                        .replace("<link rel=\"preconnect\" href=\"https://fonts.googleapis.com\">", "")
                        .replace("<link rel=\"preconnect\" href=\"https://fonts.gstatic.com\" crossorigin>", "")
                        .replace(FONT_CSS, "/assets/handwriting-fonts.css");
                    data = new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8));
                }
            }
            return new WebResourceResponse(mime,encoding,200,"OK",headers,data);
        } catch (IOException ex) { return deny(); }
    }

    private static WebResourceResponse deny() {
        return new WebResourceResponse("text/plain","UTF-8",404,"Not Found",Collections.emptyMap(),
            new ByteArrayInputStream("Not available".getBytes(StandardCharsets.UTF_8)));
    }

    private class ChromeClient extends WebChromeClient {
        @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
            if (!trusted) { callback.onReceiveValue(null); return true; }
            if(fileCallback != null) fileCallback.onReceiveValue(null);
            fileCallback=callback;
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("*/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"text/plain","text/markdown","application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document"});
            try { startActivityForResult(i,PICK_FILE); }
            catch (ActivityNotFoundException ex) { fileCallback.onReceiveValue(null);fileCallback=null;toast("Nenhum seletor de arquivos disponível."); }
            return true;
        }
        @Override public void onPermissionRequest(PermissionRequest request) { request.deny(); }
    }

    private void openExternal(String raw) {
        try {
            Uri uri=Uri.parse(raw);
            if (!"https".equals(uri.getScheme()) || uri.getHost()==null || local(uri)) return;
            startActivity(new Intent(Intent.ACTION_VIEW,uri));
        } catch (RuntimeException ex) { toast("Não foi possível abrir o link."); }
    }

    private class Bridge {
        @JavascriptInterface public boolean copy(String text) {
            if(!trusted || text==null || text.length()>1_000_000) return false;
            runOnUiThread(()->{
                android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                if(clipboard!=null) clipboard.setPrimaryClip(ClipData.newPlainText("Letras Diferentes",text));
            });
            return true;
        }
        @JavascriptInterface public String beginFile(String name,String mime,long size) {
            return trusted ? exports.begin(name,mime,size) : "";
        }
        @JavascriptInterface public boolean writeChunk(String token,String data) {return trusted && exports.append(token,data);}
        @JavascriptInterface public boolean finishFile(String token) {return trusted && exports.finish(token);}
        @JavascriptInterface public void cancelFile(String token){ if(trusted)exports.cancel(token); }
        @JavascriptInterface public boolean saveFile(String token) {
            if(!trusted || exports.get(token)==null) return false;
            runOnUiThread(()->{if(!saves.contains(token)&&!token.equals(saving)) {saves.add(token);nextSave();}});
            return true;
        }
        @JavascriptInterface public boolean shareText(String text,String title) {
            if(!trusted || text==null || text.length()>1_000_000) return false;
            runOnUiThread(()->{
                Intent intent=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text);
                try{startActivity(Intent.createChooser(intent,title==null?"Compartilhar":title));}catch(RuntimeException ex){toast("Não foi possível compartilhar.");}
            });
            return true;
        }
        @JavascriptInterface public boolean shareFiles(String json,String title) {
            if(!trusted) return false;
            try {
                JSONArray array=new JSONArray(json);
                if(array.length()<1 || array.length()>12) return false;
                ArrayList<ExportStore.Entry> files=new ArrayList<>();
                for(int i=0;i<array.length();i++){ExportStore.Entry e=exports.get(array.getString(i));if(e==null)return false;files.add(e);}
                runOnUiThread(()->showShare(files,title));
                return true;
            }catch(Exception ex){return false;}
        }
        @JavascriptInterface public boolean previewFile(String token) {
            ExportStore.Entry e=trusted?exports.get(token):null;
            if(e==null)return false;
            runOnUiThread(()->{
                Uri uri=ExportStore.uri(MainActivity.this,e);
                Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,e.mime)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                i.setClipData(ClipData.newRawUri(e.name,uri));
                try{startActivity(i);exports.release(token);}catch(ActivityNotFoundException ex){exports.cancel(token);toast("Nenhum aplicativo disponível para abrir o arquivo.");}
            });
            return true;
        }
        @JavascriptInterface public void openLink(String url) { if(trusted) runOnUiThread(()->openExternal(url)); }
        @JavascriptInterface public boolean speech(String language) {
            if(!trusted)return false;
            runOnUiThread(()->startSpeech(language));
            return true;
        }
        @JavascriptInterface public void notifyError(String message){if(trusted)toast(message);}
    }

    private void nextSave() {
        if(saving!=null || saves.isEmpty())return;
        String token=saves.removeFirst();
        ExportStore.Entry e=exports.get(token);
        if(e==null){nextSave();return;}
        saving=token;
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(e.mime).putExtra(Intent.EXTRA_TITLE,e.name).addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        try{startActivityForResult(i,SAVE_FILE);}
        catch(ActivityNotFoundException ex){saving=null;exports.cancel(token);toast("Nenhum seletor de arquivos disponível.");nextSave();}
    }

    private void showShare(ArrayList<ExportStore.Entry> files,String title) {
        ArrayList<Uri> uris=new ArrayList<>();
        String type=files.get(0).mime;
        for(ExportStore.Entry e:files){uris.add(ExportStore.uri(this,e));if(!type.equals(e.mime))type="*/*";}
        Intent i=new Intent(files.size()==1?Intent.ACTION_SEND:Intent.ACTION_SEND_MULTIPLE).setType(type)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        ClipData clip=ClipData.newRawUri(files.get(0).name,uris.get(0));
        for(int n=1;n<uris.size();n++)clip.addItem(new ClipData.Item(uris.get(n)));
        i.setClipData(clip);
        if(uris.size()==1)i.putExtra(Intent.EXTRA_STREAM,uris.get(0));else i.putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris);
        try {
            startActivity(Intent.createChooser(i,title==null?"Compartilhar":title));
            for(ExportStore.Entry e:files)exports.release(e.token);
        } catch(RuntimeException ex) {
            for(ExportStore.Entry e:files)exports.cancel(e.token);
            toast("Não foi possível compartilhar.");
        }
    }

    private void startSpeech(String language) {
        if(speechOpen)return;
        String lang=Arrays.asList("pt-BR","en-US","es-MX").contains(language)?language:"pt-BR";
        Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,lang);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT,"Fale para inserir texto");
        speechOpen=true;
        try{startActivityForResult(i,SPEECH);}
        catch(ActivityNotFoundException ex){speechOpen=false;toast("Reconhecimento de voz indisponível neste dispositivo.");}
    }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==PICK_FILE){
            ValueCallback<Uri[]> c=fileCallback;fileCallback=null;
            if(c!=null){
                Uri uri=result==RESULT_OK && data!=null?data.getData():null;
                c.onReceiveValue(uri!=null && "content".equals(uri.getScheme())?new Uri[]{uri}:null);
            }
        }else if(request==SAVE_FILE){
            String token=saving;
            if(token==null){nextSave();return;}
            ExportStore.Entry e=exports.get(token);
            Uri dest=result==RESULT_OK && data!=null?data.getData():null;
            if(dest==null||e==null){saving=null;exports.cancel(token);nextSave();return;}
            new Thread(()->{
                boolean ok=false;
                try(InputStream in=new FileInputStream(e.file); OutputStream out=getContentResolver().openOutputStream(dest,"w")){
                    if(out!=null){byte[] buffer=new byte[32768];int count;while((count=in.read(buffer))!=-1)out.write(buffer,0,count);ok=true;}
                }catch(IOException|SecurityException ex){ok=false;}
                boolean savedOk=ok;
                runOnUiThread(()->{exports.cancel(token);saving=null;toast(savedOk?"Arquivo salvo.":"Não foi possível salvar o arquivo.");if(!isFinishing())nextSave();});
            },"ld-export-save").start();
        }else if(request==SPEECH){
            speechOpen=false;
            if(result==RESULT_OK && data!=null){
                ArrayList<String> values=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                if(values!=null&&!values.isEmpty()&&trusted){
                    String text=JSONObject.quote(values.get(0));
                    web.evaluateJavascript("window.LDAndroidRuntime && window.LDAndroidRuntime.onSpeechResult("+text+")",null);
                }
            }
        }
    }

    private void toast(String message) {
        if(message==null)return;
        runOnUiThread(()->Toast.makeText(this,message.substring(0,Math.min(240,message.length())),Toast.LENGTH_SHORT).show());
    }
    private void handleBack() {
        if(web==null||!trusted){finish();return;}
        web.evaluateJavascript("window.LDAndroidRuntime ? window.LDAndroidRuntime.closeOverlay() : false",result->{
            if(web==null || isFinishing() || "true".equals(result))return;
            if(web.canGoBack())web.goBack();else finish();
        });
    }
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);if(web!=null)web.saveState(out);}
    @Override protected void onDestroy(){
        trusted=false;
        if(fileCallback!=null)fileCallback.onReceiveValue(null);
        if(web!=null){web.removeJavascriptInterface("LDNative");web.destroy();web=null;}
        super.onDestroy();
    }
}
