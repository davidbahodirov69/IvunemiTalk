package org.telegram.ui;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.util.Base64;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;
import org.telegram.messenger.SharedConfig;
import static org.telegram.messenger.AndroidUtilities.dp;

public final class DGramUpdates extends RosePage {
    // Empty until a dedicated distributor has been approved. Never point to GitHub API.
    private static final String BASE = "";
    private static final String PACKAGE = "uz.davidbahodirov.dgram";
    private static final ExecutorService worker = Executors.newSingleThreadExecutor();
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static volatile Release latest;
    private static boolean checking, downloading;
    private static int percent;
    private static String status;
    private static DGramUpdates visible;
    private static File ready;

    static final class Release {
        final long code, bytes;
        final String notes, version, digest;
        Release(JSONObject json) throws Exception {
            code=json.getLong("versionCode");
            bytes=json.getLong("bytes");
            notes=json.getString("notes");
            version=json.getString("version");
            digest=json.getString("sha256");
            require(PACKAGE.equals(json.getString("package")) && code>0 && code<=2100000000L &&
                bytes>0 && bytes<=512L*1024*1024 && digest.matches("[a-f0-9]{64}") &&
                notes.length()<=6000 && version.matches("[A-Za-z0-9._-]{1,60}"));
        }
    }
    private static void require(boolean ok) throws IOException {
        if(!ok) throw new IOException("Rejected DGram update");
    }
    private static boolean enabled(Context c) {
        return BASE.startsWith("https://") && BASE.endsWith("/") && PACKAGE.equals(c.getPackageName())
                && (c.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE)==0;
    }
    private static long code(PackageInfo p) {
        return Build.VERSION.SDK_INT>=28 ? p.getLongVersionCode() : p.versionCode;
    }
    private static int flags() {
        return Build.VERSION.SDK_INT>=28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
    }
    private static byte[] signer(PackageInfo p) throws Exception {
        require(p!=null);
        android.content.pm.Signature[] signatures=Build.VERSION.SDK_INT>=28 ?
                p.signingInfo.getApkContentsSigners() : p.signatures;
        require(signatures!=null && signatures.length==1);
        return signatures[0].toByteArray();
    }
    private static PackageInfo installed(Context c) throws Exception {
        return c.getPackageManager().getPackageInfo(PACKAGE,flags());
    }
    private static HttpsURLConnection open(String path) throws Exception {
        HttpsURLConnection http=(HttpsURLConnection)new URL(BASE+path).openConnection();
        http.setInstanceFollowRedirects(false);
        http.setUseCaches(false);
        http.setConnectTimeout(12000);
        http.setReadTimeout(30000);
        http.setRequestProperty("Accept-Encoding","identity");
        try {
            require(http.getResponseCode()==200);
            return http;
        } catch(Exception e) { http.disconnect(); throw e; }
    }
    private static Release fetch(Context c) throws Exception {
        HttpsURLConnection http=open("latest.json");
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        try(InputStream in=http.getInputStream()){
            byte[] buf=new byte[4096];
            for(int n;(n=in.read(buf))!=-1;){
                require(data.size()+n<=65536);
                data.write(buf,0,n);
            }
        } finally {http.disconnect();}
        JSONObject envelope=new JSONObject(data.toString("UTF-8"));
        byte[] payload=Base64.decode(envelope.getString("payload"),Base64.DEFAULT);
        PackageInfo self=installed(c);
        X509Certificate cert=(X509Certificate)CertificateFactory.getInstance("X.509")
                .generateCertificate(new ByteArrayInputStream(signer(self)));
        java.security.Signature verifier=java.security.Signature.getInstance("SHA256withRSA");
        verifier.initVerify(cert.getPublicKey());
        verifier.update(payload);
        require(verifier.verify(Base64.decode(envelope.getString("signature"),Base64.DEFAULT)));
        Release release=new Release(new JSONObject(new String(payload,"UTF-8")));
        return release.code>code(self)?release:null;
    }
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("dgram.update",0);}
    public static void check(Activity a,boolean manual){
        if(!enabled(a) || checking || downloading) return;
        Context c=a.getApplicationContext();
        long now=System.currentTimeMillis(), last=prefs(c).getLong("last",0);
        if(!manual && (SharedConfig.isWaitingForPasscodeEnter || SharedConfig.appLocked ||
            (now>=last && now-last<21600000))) return;
        prefs(c).edit().putLong("last",now).apply();
        checking=true;
        status="Проверка…";
        renderVisible();
        java.lang.ref.WeakReference<Activity> host=new java.lang.ref.WeakReference<>(a);
        worker.execute(()->{
            try {
                Release r=fetch(c);
                main.post(()->{
                    checking=false;
                    if(r==null || latest==null || !r.digest.equals(latest.digest)) ready=null;
                    latest=r;
                    status=r==null?"Установлена актуальная версия":"Доступна новая версия";
                    renderVisible();
                    Activity screen=host.get();
                    if(!manual && r!=null && screen!=null && screen.hasWindowFocus() && visible==null &&
                            !SharedConfig.appLocked && !SharedConfig.isWaitingForPasscodeEnter &&
                            prefs(c).getLong("shown",0)<r.code){
                        prefs(c).edit().putLong("shown",r.code).apply();
                        new android.app.AlertDialog.Builder(screen).setTitle("DGram "+r.version)
                            .setMessage(description(c,r)).setNegativeButton("Позже",null)
                            .setPositiveButton("Посмотреть",(d,i)->{
                                if(screen instanceof LaunchActivity && !SharedConfig.appLocked)
                                    ((LaunchActivity)screen).presentFragment(new DGramUpdates());
                            }).show();
                    }
                });
            } catch(Exception ex){main.post(()->{
                checking=false; status="Не удалось проверить источник или подпись обновления"; renderVisible();
            });}
        });
    }
    private static String description(Context c,Release r) {
        return android.text.format.Formatter.formatFileSize(c,r.bytes)+"\n\n"+r.notes;
    }
    private static void verify(Context c,File file,Release r) throws Exception {
        require(file.length()==r.bytes);
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(file)){
            byte[] buf=new byte[65536];
            for(int n;(n=in.read(buf))!=-1;) md.update(buf,0,n);
        }
        StringBuilder hash=new StringBuilder();
        for(byte b:md.digest()) hash.append(String.format(Locale.ROOT,"%02x",b&255));
        require(r.digest.equals(hash.toString()));
        PackageInfo self=installed(c);
        PackageInfo apk=c.getPackageManager().getPackageArchiveInfo(file.getAbsolutePath(),flags());
        require(apk!=null && PACKAGE.equals(apk.packageName) && code(apk)==r.code &&
            r.version.equals(apk.versionName) && code(self)<r.code &&
            MessageDigest.isEqual(signer(self),signer(apk)) && apk.applicationInfo!=null &&
            (apk.applicationInfo.flags & ApplicationInfo.FLAG_DEBUGGABLE)==0);
    }
    private static void download(Context c,Release r) {
        if(checking || downloading || !enabled(c) || r!=latest) return;
        downloading=true;percent=0;ready=null;status="Загрузка";
        renderVisible();
        worker.execute(()->{
            File file=new File(c.getCacheDir(),"dgram-updates/"+r.code+".apk");
            try {
                require(file.getParentFile().isDirectory() || file.getParentFile().mkdirs());
                File[] old=file.getParentFile().listFiles();
                if(old!=null) for(File other:old) if(other.getName().matches("[0-9]+[.]apk")) other.delete();
                HttpsURLConnection http=open(r.code+".apk");
                try(InputStream in=http.getInputStream(); FileOutputStream out=new FileOutputStream(file)){
                    byte[] buf=new byte[65536];
                    long total=0;
                    int reported=0;
                    for(int n;(n=in.read(buf))!=-1;){
                        total+=n; require(total<=r.bytes); out.write(buf,0,n);
                        int p=(int)(total*100/r.bytes);
                        if(p!=reported){
                            reported=p;
                            main.post(()->{percent=p;if(visible!=null)visible.progress();});
                        }
                    }
                    require(total==r.bytes);
                } finally {http.disconnect();}
                verify(c,file,r);
                main.post(()->{ready=file;downloading=false;status="SHA-256 и подпись проверены";renderVisible();});
            } catch(Exception ex){
                file.delete();
                main.post(()->{downloading=false;status="Загрузка или проверка APK не удалась";renderVisible();});
            }
        });
    }
    private void install(Release r) {
        Activity a=getParentActivity();
        if(a==null || ready==null || checking || downloading || r!=latest || !enabled(a)) return;
        try {
            if(Build.VERSION.SDK_INT>=26 && !a.getPackageManager().canRequestPackageInstalls()){
                a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+PACKAGE)));
                return;
            }
            File file=ready;
            downloading=true;percent=100;status="Повторная проверка";renderVisible();
            worker.execute(()->{
                try {
                    verify(a,file,r);
                    main.post(()->{
                        downloading=false;status="Готово к установке";renderVisible();
                        if(visible!=this || a.isFinishing() || !a.hasWindowFocus() || SharedConfig.appLocked) return;
                        try {
                            Uri uri=FileProvider.getUriForFile(a,PACKAGE+".provider",file);
                            a.startActivity(new Intent(Intent.ACTION_INSTALL_PACKAGE,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                        } catch(Exception e){status="Не удалось открыть установщик";renderVisible();}
                    });
                } catch(Exception e){
                    file.delete();
                    main.post(()->{ready=null;downloading=false;status="Файл не прошёл проверку";renderVisible();});
                }
            });
        } catch(Exception e){status="Установка из этого источника недоступна";renderVisible();}
    }
    private ProgressBar bar;
    private TextView value;
    private static void renderVisible(){if(visible!=null) visible.populate();}
    private void progress(){
        if(bar!=null){bar.setProgress(percent);value.setText(percent==100?"Проверка APK…":percent+" %");}
    }
    @Override String title(){return "Обновления DGram";}
    @Override public void onResume(){super.onResume();visible=this;if(body!=null) populate();}
    @Override public void onPause(){if(visible==this) visible=null;super.onPause();}
    @Override public void onFragmentDestroy(){if(visible==this) visible=null;super.onFragmentDestroy();}
    @Override void populate(){
        body.removeAllViews();bar=null;
        Context c=body.getContext();
        boolean active=enabled(c);
        LinearLayout info=card(null);
        brand(info,active?"Автопроверка при открытии раз в 6 часов":"Автопроверка отключена");
        if(!active){
            row(info,"Источник не подключён","Для этого выпуска сетевые запросы обновлений отключены.",null,null);
            return;
        }
        row(info,status==null?"Можно проверить вручную":status,null,null,null);
        Release r=latest;
        if(r!=null) row(card("Что нового"),"DGram "+r.version,description(c,r),null,null);
        if(downloading){
            bar=new ProgressBar(c,null,android.R.attr.progressBarStyleHorizontal);
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
            body.addView(bar,-1,dp(24));
            value=label("",15,readable(ink,bg),true);body.addView(value);progress();
        }else if(!checking){
            if(r!=null){
                if(ready!=null)button("Установить",()->install(r));
                else button("Скачать",()->download(c.getApplicationContext(),r));
            }
            button("Проверить обновления",()->check(getParentActivity(),true));
        }
    }
}
