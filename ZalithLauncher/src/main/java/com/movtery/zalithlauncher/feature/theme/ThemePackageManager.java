package com.movtery.zalithlauncher.feature.theme;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import com.movtery.zalithlauncher.feature.background.BackgroundManager;
import com.movtery.zalithlauncher.feature.background.BackgroundType;
import com.movtery.zalithlauncher.utils.path.PathManager;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Downloads and atomically installs complete Cloud theme ZIP packages. */
public final class ThemePackageManager {
 public interface Listener { void onProgress(int percent,String stage); void onComplete(boolean success,String message); }
 private static final String PREFS="cloud_theme_packages", PROMPTED="jinwoo_prompt_shown";
 private static final String[] IDS={"jinwoo","gojo","sukuna","killua","raiden","makima","2b","boa"};
 private static final String[] SLOTS={"main","sidebar","welcome","version","account","picture"};
 private static final long MAX_ZIP=400L*1024*1024, MAX_EXPANDED=600L*1024*1024;
 private static final ExecutorService EXEC=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"Cloud-Theme-Installer");t.setDaemon(true);return t;});
 private static final Handler MAIN=new Handler(Looper.getMainLooper());
 private ThemePackageManager(){}
 public static File root(Context c){File f=new File(c.getFilesDir(),"themes");if(!f.exists())f.mkdirs();return f;}
 public static boolean isInstalled(Context c,int i){if(i<0||i>=IDS.length)return false;File dir=new File(root(c),IDS[i]);File mf=new File(dir,"theme.json");if(!mf.isFile())return false;try{JSONObject rootJson=new JSONObject(read(mf));if(!IDS[i].equals(rootJson.optString("id")))return false;JSONObject m=rootJson.getJSONObject("installedFiles");for(String slot:SLOTS){String name=m.getString(slot);if(!safeInstalledName(slot,name))return false;File f=new File(dir,name);if(!f.isFile()||f.length()<512)return false;}return true;}catch(Throwable t){return false;}}
 public static String[] idsForThemes(){return IDS.clone();}
 public static File getMainWallpaperFile(Context c,int index){
  if(index<0||index>=IDS.length)return null;
  try{File dir=new File(root(c),IDS[index]);JSONObject m=new JSONObject(read(new File(dir,"theme.json"))).getJSONObject("installedFiles");String stored=m.getString("main");if(!safeInstalledName("main",stored))return null;String ext=ext(stored);File bg=new File(PathManager.DIR_BACKGROUND,"Cloud Theme "+IDS[index]+ext);return bg.isFile()?bg:null;}catch(Throwable t){return null;}
 }
 public static boolean wasPrompted(Context c){return c.getSharedPreferences(PREFS,0).getBoolean(PROMPTED,false);}
 public static void markPrompted(Context c){c.getSharedPreferences(PREFS,0).edit().putBoolean(PROMPTED,true).apply();}
 /** Human-readable source resolution summary for the theme-store card. */
 public static String resolutionLabel(Context c,int i){
  if(i<0||i>=IDS.length)return "";
  try{return new JSONObject(readAsset(c,"themes/catalog.json")).getJSONArray("themes").getJSONObject(i).optString("resolution","");}
  catch(Throwable ignored){return "";}
 }
 private static boolean bundledInstallRunning;
 /**
  * Install every missing bundled theme silently from APK assets. Returns true only when
  * this call started work; online-only themes are never downloaded by this method.
  */
 public static boolean installMissingBundled(Context c,Listener listener){
  synchronized(ThemePackageManager.class){
   if(bundledInstallRunning)return false;
   boolean missing=false;
   for(int i=0;i<IDS.length;i++)if(isBundled(c,i)&&!isInstalled(c,i)){missing=true;break;}
   if(!missing)return false;
   bundledInstallRunning=true;
  }
  installNextBundled(c.getApplicationContext(),0,listener,new int[]{0});
  return true;
 }
 private static void installNextBundled(Context c,int start,Listener listener,int[] failures){
  int i=start;
  while(i<IDS.length&&(!isBundled(c,i)||isInstalled(c,i)))i++;
  if(i>=IDS.length){
   synchronized(ThemePackageManager.class){bundledInstallRunning=false;}
   done(listener,failures[0]==0,failures[0]==0?"Bundled themes are ready offline.":failures[0]+" bundled theme package(s) could not be installed.");
   return;
  }
  final int index=i;
  download(c,index,new Listener(){
   @Override public void onProgress(int p,String stage){if(listener!=null)listener.onProgress(p,stage);}
   @Override public void onComplete(boolean ok,String message){
    if(!ok)failures[0]++;
    installNextBundled(c,index+1,listener,failures);
   }
  });
 }
 public static String packageUrl(Context c,int i){if(i<0||i>=IDS.length)return "";try{JSONObject cat=new JSONObject(readAsset(c,"themes/catalog.json"));String u=cat.getJSONArray("themes").getJSONObject(i).optString("packageUrl","").trim();return c.getSharedPreferences(PREFS,0).getString("url_"+IDS[i],u).trim();}catch(Throwable t){return "";}}
 /** Allows the user/developer to configure a package URL without rebuilding the APK. */
 public static void setPackageUrl(Context c,int i,String u){if(i>=0&&i<IDS.length&&u!=null)c.getSharedPreferences(PREFS,0).edit().putString("url_"+IDS[i],u.trim()).apply();}
 public static void download(Context c,int i,Listener l){if(i<0||i>=IDS.length){done(l,false,"Unknown theme.");return;}String u=packageUrl(c,i);if(isBundled(c,i)){final Context a=c.getApplicationContext();EXEC.execute(()->worker(a,i,u,l));return;}if(u.isEmpty()){done(l,false,"Package URL is empty. Add a direct HTTPS ZIP URL in assets/themes/catalog.json.");return;}if(!u.toLowerCase(Locale.ROOT).startsWith("https://")){done(l,false,"Theme package links must use HTTPS.");return;}final Context app=c.getApplicationContext();EXEC.execute(()->worker(app,i,u,l));}
 private static void worker(Context c,int i,String url,Listener l){String id=IDS[i];File base=root(c),zip=new File(base,id+".download"),stage=new File(base,id+".staging");HttpURLConnection conn=null;try{delete(stage);stage.mkdirs();if(isBundled(c,i)){progress(l,0,"Preparing");try(InputStream in=c.getAssets().open(bundlePath(i));FileOutputStream out=new FileOutputStream(zip)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}}else{progress(l,0,"Connecting");conn=(HttpURLConnection)new URL(url).openConnection();conn.setConnectTimeout(15000);conn.setReadTimeout(30000);conn.setInstanceFollowRedirects(true);conn.setRequestProperty("User-Agent","CloudLauncher-ThemeStore/1");int code=conn.getResponseCode();if(!"https".equalsIgnoreCase(conn.getURL().getProtocol()))throw new IOException("Theme download redirected to a non-HTTPS URL.");if(code==404)throw new IOException("Theme ZIP not found (HTTP 404). Upload "+id+".zip to the release first.");if(code<200||code>=300)throw new IOException("Download failed: HTTP "+code);int expected=conn.getContentLength();if(expected>MAX_ZIP)throw new IOException("Theme package exceeds 400 MB.");try(InputStream in=new BufferedInputStream(conn.getInputStream());FileOutputStream out=new FileOutputStream(zip)){byte[] b=new byte[65536];long total=0;int n;while((n=in.read(b))!=-1){total+=n;if(total>MAX_ZIP)throw new IOException("Theme package exceeds 400 MB.");out.write(b,0,n);if(expected>0)progress(l,(int)Math.min(60,total*60/expected),"Downloading");}out.getFD().sync();}
 verifySha256(c,i,zip);}
 progress(l,65,"Validating package");JSONObject manifest;JSONObject installed=new JSONObject();long expanded=0;try(ZipFile z=new ZipFile(zip)){ZipEntry me=z.getEntry("theme.json");if(me==null||me.isDirectory()||me.getSize()>65536)throw new IOException("theme.json is missing or too large.");try(InputStream in=z.getInputStream(me)){manifest=new JSONObject(read(in));}if(!id.equals(manifest.optString("id")))throw new IOException("Package ID does not match selected theme.");JSONObject files=manifest.optJSONObject("files");if(files==null)throw new IOException("Package manifest has no files map.");for(String slot:SLOTS){String entryName=files.optString(slot,"");safe(entryName);ZipEntry e=z.getEntry(entryName);if(e==null||e.isDirectory())throw new IOException("Missing required file: "+slot);String ext=ext(entryName);validate(slot,ext);File dst=new File(stage,slot+ext);try(InputStream in=z.getInputStream(e);FileOutputStream out=new FileOutputStream(dst)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1){expanded+=n;if(expanded>MAX_EXPANDED)throw new IOException("Expanded package exceeds 600 MB.");out.write(b,0,n);}out.getFD().sync();}if(dst.length()<512)throw new IOException("Invalid or empty file: "+slot);installed.put(slot,dst.getName());}}
 manifest.put("installedFiles",installed);try(FileOutputStream out=new FileOutputStream(new File(stage,"theme.json"))){out.write(manifest.toString(2).getBytes("UTF-8"));out.getFD().sync();}
 progress(l,90,"Installing");File dest=new File(base,id),old=new File(base,id+".old");delete(old);if(dest.exists()&&!dest.renameTo(old))throw new IOException("Cannot stage current theme files.");if(!stage.renameTo(dest)){if(old.exists())old.renameTo(dest);throw new IOException("Could not finalize theme installation.");}
 try{installMain(c,i,new File(dest,installed.getString("main")));}catch(Throwable e){delete(dest);if(old.exists())old.renameTo(dest);throw e;}
 delete(old);progress(l,100,"Ready");done(l,true,ThemeManager.NAMES[i]+" downloaded and installed.");
 }catch(Throwable t){delete(stage);done(l,false,t.getMessage()==null?"Theme download failed.":t.getMessage());}finally{if(conn!=null)conn.disconnect();zip.delete();}}
 private static String bundlePath(int i){return "themes/packages/"+IDS[i]+".zip";}
 /** True when this theme's ZIP ships inside the APK, so no network is needed. */
 public static boolean isBundled(Context c,int i){if(i<0||i>=IDS.length)return false;try(InputStream in=c.getAssets().open(bundlePath(i))){return true;}catch(IOException e){return false;}}
 /** Optional integrity check: only enforced when catalog.json has a sha256 for this theme and the URL was not replaced. */
 private static void verifySha256(Context c,int i,File zip)throws Exception{
  JSONObject t=new JSONObject(readAsset(c,"themes/catalog.json")).getJSONArray("themes").getJSONObject(i);
  String want=t.optString("sha256","").trim();
  if(want.isEmpty()||!t.optString("packageUrl","").trim().equals(packageUrl(c,i)))return;
  java.security.MessageDigest md=java.security.MessageDigest.getInstance("SHA-256");
  try(InputStream in=new FileInputStream(zip)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)md.update(b,0,n);}
  StringBuilder s=new StringBuilder();for(byte x:md.digest())s.append(String.format(Locale.ROOT,"%02x",x&255));
  if(!s.toString().equalsIgnoreCase(want))throw new IOException("Theme package checksum does not match.");
 }
 private static void installMain(Context c,int i,File src)throws Exception{File d=PathManager.DIR_BACKGROUND;if(!d.exists())d.mkdirs();String name="Cloud Theme "+IDS[i]+src.getName().substring(src.getName().lastIndexOf('.'));File tmp=new File(d,name+".tmp"),dst=new File(d,name);try(InputStream in=new FileInputStream(src);FileOutputStream out=new FileOutputStream(tmp)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)out.write(b,0,n);out.getFD().sync();}if(!tmp.renameTo(dst)){tmp.delete();throw new IOException("Could not install theme background.");}}
 private static boolean safeInstalledName(String slot,String name){if(name==null||!name.startsWith(slot+".")||name.contains("/")||name.contains("\\")||name.contains(".."))return false;try{validate(slot,ext(name));return true;}catch(Exception e){return false;}}
 private static void safe(String n)throws IOException{if(n.isEmpty()||n.startsWith("/")||n.contains("..")||n.contains("\\")||n.contains(":"))throw new IOException("Unsafe ZIP entry path.");}
 private static String ext(String n)throws IOException{int p=n.lastIndexOf('.');if(p<0)throw new IOException("Theme file extension missing.");return n.substring(p).toLowerCase(Locale.ROOT);}
 private static void validate(String s,String e)throws IOException{boolean ok="main".equals(s)?(e.equals(".mp4")||e.equals(".webm")||e.equals(".webp")||e.equals(".png")||e.equals(".jpg")):(e.equals(".webp")||e.equals(".gif")||e.equals(".png")||e.equals(".jpg")||e.equals(".jpeg")||e.equals(".mp4")||e.equals(".webm"));if(!ok)throw new IOException("Unsupported "+s+" file type: "+e);}
 private static String readAsset(Context c,String p)throws Exception{try(InputStream in=c.getAssets().open(p)){return read(in);}}
 private static String read(File f)throws Exception{try(InputStream in=new FileInputStream(f)){return read(in);}}
 private static String read(InputStream in)throws Exception{ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)o.write(b,0,n);return o.toString("UTF-8");}
 private static void delete(File f){if(!f.exists())return;File[] a=f.listFiles();if(a!=null)for(File x:a)delete(x);f.delete();}
 private static void progress(Listener l,int p,String s){if(l!=null)MAIN.post(()->l.onProgress(p,s));}
 private static void done(Listener l,boolean ok,String s){if(l!=null)MAIN.post(()->l.onComplete(ok,s));}
}
