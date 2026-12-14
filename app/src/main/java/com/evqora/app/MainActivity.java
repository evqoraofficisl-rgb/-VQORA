package com.evqora.app;
import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebChromeClient;
import android.widget.Toast;

public class MainActivity extends Activity {
 private WebView web;
 public class AppBridge {
  @JavascriptInterface public void openInstagram(){runOnUiThread(()->launchApp("com.instagram.android",Uri.parse("instagram://user?username=evqora.fashion"),"Instagram"));}
  @JavascriptInterface public void rateApp(){runOnUiThread(()->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id=com.evqora.app")));}catch(Exception e){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id=com.evqora.app")));}catch(Exception ignored){Toast.makeText(MainActivity.this,"Google Play could not be opened.",Toast.LENGTH_LONG).show();}}});}
  @JavascriptInterface public void openWhatsApp(){runOnUiThread(()->launchApp("com.whatsapp",Uri.parse("whatsapp://send?phone=919117860170"),"WhatsApp"));}
  @JavascriptInterface public void openWhatsAppWithMessage(String message){String safe=message==null?"":message;runOnUiThread(()->launchApp("com.whatsapp",Uri.parse("whatsapp://send?phone=919117860170&text="+Uri.encode(safe)),"WhatsApp"));}
 }
 private void launchApp(String packageName,Uri uri,String appName){
  try{Intent intent=new Intent(Intent.ACTION_VIEW,uri);intent.setPackage(packageName);intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(intent);}
  catch(Exception e){Toast.makeText(this,appName+" app installed nahi hai. Pehle app install karein.",Toast.LENGTH_LONG).show();}
 }
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
  getWindow().setStatusBarColor(Color.WHITE);getWindow().setNavigationBarColor(Color.WHITE);
  getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  web=new WebView(this);setContentView(web);
  WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
  web.addJavascriptInterface(new AppBridge(),"AndroidApps");
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){return handleWebUrl(request.getUrl());}
   @Override public boolean shouldOverrideUrlLoading(WebView view,String url){return handleWebUrl(Uri.parse(url));}
   private boolean handleWebUrl(Uri uri){
    String scheme=uri.getScheme()==null?"":uri.getScheme();
    if(!scheme.equals("http")&&!scheme.equals("https"))return true;
    return false;
   }
  });
  web.setWebChromeClient(new WebChromeClient());web.loadUrl("file:///android_asset/index.html");
 }
 @Override public void onBackPressed(){if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
}