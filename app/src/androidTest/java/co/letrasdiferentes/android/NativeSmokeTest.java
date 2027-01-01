package co.letrasdiferentes.android;

import android.app.Instrumentation;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiObject2;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;

public class NativeSmokeTest {
    private final Instrumentation inst = InstrumentationRegistry.getInstrumentation();
    private final Context context = inst.getTargetContext();
    private final UiDevice device = UiDevice.getInstance(inst);
    private MainActivity activity;
    private WebView web;
    private static final String HOST = "https://appassets.androidplatform.net";

    private WebView findWeb(View view) {
        if (view instanceof WebView) return (WebView) view;
        if (view instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)view;
            for (int i=0;i<group.getChildCount();i++) {
                WebView child=findWeb(group.getChildAt(i)); if(child!=null)return child;
            }
        }
        return null;
    }
    private String eval(String js) throws Exception {
        AtomicReference<String> result=new AtomicReference<>();
        CountDownLatch done=new CountDownLatch(1);
        inst.runOnMainSync(()->web.evaluateJavascript(js,value->{result.set(value);done.countDown();}));
        assertTrue("WebView evaluation timeout: "+js,done.await(12,TimeUnit.SECONDS));
        return result.get();
    }
    private void awaitTrue(String js) throws Exception {
        long end=SystemClock.elapsedRealtime()+45000;
        String last=null;
        do {last=eval(js);if("true".equals(last))return;SystemClock.sleep(250);}
        while(SystemClock.elapsedRealtime()<end);
        fail("WebView condition failed: "+js+" result="+last);
    }
    private void load(String path) throws Exception {
        inst.runOnMainSync(()->web.loadUrl(HOST+path));
        awaitTrue("location.pathname==="+JSONObject.quote(path)+" && document.readyState==='complete' && !!window.LDAndroidRuntime && window.FSDMarketFonts?.getScope('quick').length===316 && window.FSD_SYMBOLS_3418?.length===3418");
    }
    private void setInput(String id,String text) throws Exception {
        eval("(()=>{const e=document.getElementById("+JSONObject.quote(id)+");e.value="+JSONObject.quote(text)+";e.dispatchEvent(new Event('input',{bubbles:true}));return true;})()");
    }
    private void tab(String key) throws Exception {
        assertEquals("true",eval("(()=>{document.querySelector('.lf-tab[data-tab="+key+"]').click();return true;})()"));
        awaitTrue("document.querySelector('.lf-tab[data-tab="+key+"]').classList.contains('lf-active')");
        SystemClock.sleep(700);
    }
    private void click(String id) throws Exception {
        assertEquals("true",eval("(()=>{const e=document.getElementById("+JSONObject.quote(id)+");e.click();return true;})()"));
    }
    private void assertClipboard(String expected) throws Exception {
        long end=SystemClock.elapsedRealtime()+12000;
        AtomicReference<String> value=new AtomicReference<>();
        do {
            inst.runOnMainSync(()->{
                ClipboardManager clipboard=(ClipboardManager)context.getSystemService(Context.CLIPBOARD_SERVICE);
                ClipData clip=clipboard.getPrimaryClip();
                if(clip!=null && clip.getItemCount()>0) value.set(clip.getItemAt(0).coerceToText(context).toString());
            });
            if(expected.equals(value.get()))return;
            SystemClock.sleep(200);
        }while(SystemClock.elapsedRealtime()<end);
        assertEquals("Real Android clipboard",expected,value.get());
    }
    private void requireSystemUi(String label,boolean documentPicker) {
        long end=SystemClock.elapsedRealtime()+15000;
        String current=null;
        do {
            current=device.getCurrentPackageName();
            if(current!=null&&!context.getPackageName().equals(current)&&
                    (documentPicker?current.toLowerCase().contains("documentsui"):
                       (current.equals("android")||current.toLowerCase().contains("intentresolver")))) {
                System.out.println("PASS native "+label+": "+current);
                return;
            }
            SystemClock.sleep(250);
        }while(SystemClock.elapsedRealtime()<end);
        fail("Expected Android "+label+"; foreground="+current);
    }
    private void returnToApp() {
        device.pressBack();
        long end=SystemClock.elapsedRealtime()+15000;
        do {if(context.getPackageName().equals(device.getCurrentPackageName()))return;SystemClock.sleep(250);}
        while(SystemClock.elapsedRealtime()<end);
        fail("App did not resume after system UI");
    }
    private void tapSelector(String css) throws Exception {
        eval("(()=>{const e=document.querySelector("+JSONObject.quote(css)+");e.scrollIntoView({block:'center',behavior:'instant'});return true;})()");
        SystemClock.sleep(1300);
        device.waitForIdle(3000);
        String coords=eval("(()=>{const e=document.querySelector("+JSONObject.quote(css)+");const r=e.getBoundingClientRect();const x=r.left+r.width/2,y=r.top+r.height/2;const hit=document.elementFromPoint(x,y);return [x,y,innerWidth,innerHeight,!!hit&&!!hit.closest("+JSONObject.quote(css)+")];})()");
        JSONArray a=new JSONArray(coords);
        assertTrue("Target must be visible and not obscured by another HTML element: "+coords,a.getBoolean(4));
        UiObject2 accessible=device.findObject(By.text("Escolher arquivo"));
        if(accessible!=null) {
            System.out.println("TAP accessible bounds "+accessible.getVisibleBounds());
            accessible.click();return;
        }
        int[] bounds=new int[4];
        inst.runOnMainSync(()->{int[] xy=new int[2];web.getLocationOnScreen(xy);bounds[0]=xy[0];bounds[1]=xy[1];bounds[2]=web.getWidth();bounds[3]=web.getHeight();});
        double scale=bounds[2]/a.getDouble(2);
        int x=bounds[0]+(int)(a.getDouble(0)*scale), y=bounds[1]+(int)(a.getDouble(1)*scale);
        System.out.println("TAP actual selector "+css+" "+coords+" @ "+x+","+y);
        assertTrue("Coordinate tap "+css,device.click(x,y));
    }
    private void screenshot(String name) {
        SystemClock.sleep(1200);
        java.io.File dir=new java.io.File(context.getExternalFilesDir(null),"emulator-qa");
        dir.mkdirs();
        assertTrue("Capture screenshot "+name,device.takeScreenshot(new java.io.File(dir,name+".png")));
    }
    @Test public void offlineWebViewAndNativeAndroidBoundary() throws Exception {
        assertEquals(PackageManager.PERMISSION_DENIED,context.getPackageManager().checkPermission("android.permission.INTERNET",context.getPackageName()));
        Intent intent=new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        activity=(MainActivity)inst.startActivitySync(intent);
        inst.runOnMainSync(()->web=findWeb(activity.getWindow().getDecorView()));
        assertNotNull("Real Android WebView",web);
        try {
            for(String path:new String[]{"/","/us/","/mx/"}) {
                load(path);
                assertEquals("4",eval("document.querySelectorAll('.lf-tab').length"));
                assertEquals("300",eval("window.FSDMarketFonts.getScope('game').length"));
                assertEquals("true",eval("!!window.LDNative && !document.querySelector('link[href*=\"fonts.googleapis.com\"],link[href*=\"fonts.gstatic.com\"]')"));
                System.out.println("PASS native locale "+path);
            }
            load("/");
            eval("window.__fontAudit=null;(async()=>{for(const family of ['Allura','Caveat','Caveat Brush','Dancing Script','Great Vibes','Pacifico','Patrick Hand','Sacramento','Satisfy']){const faces=await document.fonts.load('400 22px '+JSON.stringify(family));if(!faces.length||faces.some(f=>f.status!=='loaded'))throw Error(family);}window.__fontAudit=true;})().catch(e=>window.__fontAudit=String(e));true");
            awaitTrue("window.__fontAudit===true");
            System.out.println("PASS 9 local fonts");
            tab("quick");setInput("quick-input","Ação Brasil");
            awaitTrue("document.getElementById('quick-grid').__fsdRawValue==='Ação Brasil'");
            click("fsd-aesthetic-generate");awaitTrue("!!document.getElementById('fsd-aesthetic-output').textContent.trim()");
            screenshot("quick");click("quick-copy");assertClipboard("Ação Brasil");SystemClock.sleep(6500);
            System.out.println("PASS quick, aesthetic, Android clipboard");
            tab("bio");setInput("bio-input","Brasil\nCriador");screenshot("bio");click("bio-copy");assertClipboard("Brasil\nCriador");SystemClock.sleep(6500);
            tab("pro");setInput("lf194-input","Brasil");click("lf194-btn-random");awaitTrue("!!document.getElementById('lf194-preview').textContent.trim()");
            System.out.println("PASS bio and game");screenshot("game");
            tab("writer");setInput("tw-editor","João — café");click("tw-btn-copy");assertClipboard("João — café");SystemClock.sleep(6500);
            // Real WebView File parser, including Unicode; actual picker is exercised separately.
            eval("(()=>{const dt=new DataTransfer();dt.items.add(new File(['Olá, São Paulo!'],'fixture.txt',{type:'text/plain'}));const input=document.getElementById('tw-file-input');input.files=dt.files;input.dispatchEvent(new Event('change',{bubbles:true}));return true;})()");
            awaitTrue("document.getElementById('tw-editor').value==='Olá, São Paulo!'");
            System.out.println("PASS native WebView TXT import parser");screenshot("writer");
            // Real, read-only content provider receives the bytes staged through the JS bridge.
            String quoted=eval("(()=>{const t=LDNative.beginFile('probe.txt','text/plain',5);if(!t||!LDNative.writeChunk(t,'SGVsbG8=')||!LDNative.finishFile(t))return '';return t;})()");
            String token=(String)new org.json.JSONTokener(quoted).nextValue();
            assertNotEquals("",token);
            Uri uri=Uri.parse("content://"+context.getPackageName()+".exports/"+token+"/probe.txt");
            assertEquals("text/plain",context.getContentResolver().getType(uri));
            try(InputStream in=context.getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){
                assertNotNull(in);byte[] buf=new byte[128];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);assertArrayEquals("Hello".getBytes(java.nio.charset.StandardCharsets.UTF_8),out.toByteArray());
            }
            eval("LDNative.cancelFile("+JSONObject.quote(token)+");true");
            System.out.println("PASS JS-to-native staging and content provider");
            // Exercise actual Android file chooser with a trusted touch.
            eval("document.getElementById('tw-more-panel').hasAttribute('hidden') && document.getElementById('tw-btn-more').click();true");
            awaitTrue("!document.getElementById('tw-more-panel').hasAttribute('hidden')");
            eval("document.getElementById('tw-upload-panel').style.display==='none' && document.getElementById('tw-btn-upload').click();true");
            awaitTrue("!!document.getElementById('tw-upload-area').getBoundingClientRect().height");
            screenshot("before-picker");
            tapSelector("#tw-upload-area button");
            requireSystemUi("open-document picker",true);returnToApp();
            eval("window.LDAndroidRuntime.saveBlob(new Blob(['Hello'],{type:'text/plain'}),'probe.txt');true");
            requireSystemUi("create-document picker",true);returnToApp();
            eval("window.LDNative.shareText('Letras Diferentes test','Compartilhar');true");
            requireSystemUi("share chooser",false);returnToApp();
            // Android Back must close a visible in-app modal before navigating away.
            eval("(()=>{const m=document.getElementById('tw-fonts-modal');m.classList.add('open');return true;})()");
            device.pressBack();
            awaitTrue("!document.getElementById('tw-fonts-modal').classList.contains('open')");
            System.out.println("PASS Android back behavior");
            System.out.println("PASS all required native smoke checks");
        } finally {
            if(activity!=null) inst.runOnMainSync(()->activity.finish());
        }
    }
}
