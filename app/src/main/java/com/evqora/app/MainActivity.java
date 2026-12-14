package com.evqora.app;
import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.view.View;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebChromeClient;

public class MainActivity extends Activity {
 private WebView web;
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  getWindow().clearFlags( android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN );
  getWindow().setStatusBarColor(Color.WHITE);
  getWindow().setNavigationBarColor(Color.WHITE);
  getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  web=new WebView(this);
  setContentView(web);
  WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
  web.setWebViewClient(new WebViewClient(){
   private boolean openExternal(String url){
    Uri uri=Uri.parse(url);
    String host=uri.getHost()==null?"":uri.getHost().toLowerCase();
    boolean instagram=host.equals("instagram.com")||host.endsWith(".instagram.com");
    boolean whatsapp=host.equals("wa.me")||host.endsWith(".whatsapp.com");
    if(!instagram&&!whatsapp)return false;
    try{
     Intent appIntent=new Intent(Intent.ACTION_VIEW,uri);
     if(instagram)appIntent.setPackage("com.instagram.android");
     else appIntent.setPackage("com.whatsapp");
     startActivity(appIntent);
    }catch(Exception appMissing){
     try{startActivity(new Intent(Intent.ACTION_VIEW,uri));}catch(Exception ignored){}
    }
    return true;
   }
   @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request){
    return openExternal(request.getUrl().toString());
   }
   @Override public boolean shouldOverrideUrlLoading(WebView view,String url){
    return openExternal(url);
   }
  });
  web.setWebChromeClient(new WebChromeClient());
  web.loadUrl("file:///android_asset/index.html");
 }
 @Override public void onBackPressed(){if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
}