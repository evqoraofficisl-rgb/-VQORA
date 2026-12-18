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
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import java.util.concurrent.TimeUnit;

public class MainActivity extends Activity {
 private WebView web;
 private FirebaseAuth auth;
 private String verificationId;
 public class AppBridge {
  @JavascriptInterface public void openInstagram(){runOnUiThread(()->launchApp("com.instagram.android",Uri.parse("instagram://user?username=evqora.fashion"),"Instagram"));}
  @JavascriptInterface public void rateApp(){runOnUiThread(()->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id=com.evqora.app")));}catch(Exception e){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id=com.evqora.app")));}catch(Exception ignored){Toast.makeText(MainActivity.this,"Google Play could not be opened.",Toast.LENGTH_LONG).show();}}});}
  @JavascriptInterface public void openWhatsApp(){runOnUiThread(()->launchApp("com.whatsapp",Uri.parse("whatsapp://send?phone=919117860170"),"WhatsApp"));}
  @JavascriptInterface public void openWhatsAppWithMessage(String message){String safe=message==null?"":message;runOnUiThread(()->launchApp("com.whatsapp",Uri.parse("whatsapp://send?phone=919117860170&text="+Uri.encode(safe)),"WhatsApp"));}
  @JavascriptInterface public void sendOtp(String phone){runOnUiThread(()->beginPhoneVerification(phone));}
  @JavascriptInterface public void verifyOtp(String code){runOnUiThread(()->finishPhoneVerification(code));}
 }
 private void launchApp(String packageName,Uri uri,String appName){
  try{
   Intent intent=new Intent(Intent.ACTION_VIEW,uri);
   intent.setPackage(packageName);
   startActivity(intent);
  }catch(Exception e){
   Uri webUri;
   if("Instagram".equals(appName)) webUri=Uri.parse("https://www.instagram.com/evqora.fashion/");
   else webUri=Uri.parse("https://wa.me/919117860170");
   try{startActivity(new Intent(Intent.ACTION_VIEW,webUri));}
   catch(Exception ignored){Toast.makeText(this,appName+" link could not be opened. Please check your internet connection.",Toast.LENGTH_LONG).show();}
  }
 }
 private void js(String function,String value){
  if(web==null)return;
  String safe=value==null?"":value.replace("\\","\\\\").replace("'","\\'").replace("\n"," ");
  runOnUiThread(()->{if(web!=null)web.evaluateJavascript("window."+function+"('"+safe+"')",null);});
 }
 private void beginPhoneVerification(String phone){
  if(auth==null){js("onOtpError","Firebase authentication is not initialized.");return;}
  if(phone==null||!phone.matches("^\\+[1-9]\\d{7,14}$")){js("onOtpError","Enter a valid mobile number with country code.");return;}
  PhoneAuthOptions options=PhoneAuthOptions.newBuilder(auth)
   .setPhoneNumber(phone)
   .setTimeout(60L,TimeUnit.SECONDS)
   .setActivity(this)
   .setCallbacks(new PhoneAuthProvider.OnVerificationStateChangedCallbacks(){
    @Override public void onVerificationCompleted(PhoneAuthCredential credential){signInWithPhoneCredential(credential);}
    @Override public void onVerificationFailed(com.google.firebase.FirebaseException e){js("onOtpError",e.getMessage()==null?"Phone verification failed.":e.getMessage());}
    @Override public void onCodeSent(String id,PhoneAuthProvider.ForceResendingToken token){verificationId=id;js("onOtpCodeSent","");}
    @Override public void onCodeAutoRetrievalTimeOut(String id){verificationId=id;js("onOtpCodeSent","");}
   }).build();
  PhoneAuthProvider.verifyPhoneNumber(options);
 }
 private void finishPhoneVerification(String code){
  if(verificationId==null||verificationId.isEmpty()){js("onOtpError","Please request a new OTP first.");return;}
  if(code==null||!code.matches("^\\d{6}$")){js("onOtpError","Enter the 6-digit OTP.");return;}
  PhoneAuthCredential credential=PhoneAuthProvider.getCredential(verificationId,code);
  signInWithPhoneCredential(credential);
 }
 private void signInWithPhoneCredential(PhoneAuthCredential credential){
  auth.signInWithCredential(credential).addOnCompleteListener(this,task->{
   if(task.isSuccessful()){verificationId=null;js("onOtpVerified","");}
   else{js("onOtpError",task.getException()==null?"OTP verification failed.":task.getException().getMessage());}
  });
 }
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
  getWindow().setStatusBarColor(Color.rgb(246,240,228));getWindow().setNavigationBarColor(Color.WHITE);
  getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  try{FirebaseApp.initializeApp(this);auth=FirebaseAuth.getInstance();}catch(Exception e){auth=null;}
  web=new WebView(this);setContentView(web);
  WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
  web.addJavascriptInterface(new AppBridge(),"AndroidApps");
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){return handleWebUrl(request.getUrl());}
   @Override public boolean shouldOverrideUrlLoading(WebView view,String url){return handleWebUrl(Uri.parse(url));}
   private boolean handleWebUrl(Uri uri){
    String scheme=uri.getScheme()==null?"":uri.getScheme().toLowerCase();
    if(scheme.equals("file")||scheme.equals("about")||scheme.equals("javascript")||scheme.equals("data"))return false;
    try{
     if(scheme.equals("http")||scheme.equals("https")){
      String host=uri.getHost()==null?"":uri.getHost().toLowerCase();
      if(host.equals("evqoraofficisl-rgb.github.io"))return false;
     }
     Intent intent=new Intent(Intent.ACTION_VIEW,uri);
     startActivity(intent);
    }catch(Exception e){Toast.makeText(MainActivity.this,"Link could not be opened.",Toast.LENGTH_SHORT).show();}
    return true;
   }
  });
  web.setWebChromeClient(new WebChromeClient());
  if(BuildConfig.FLAVOR.equals("admin"))web.loadUrl("https://evqoraofficisl-rgb.github.io/-VQORA/admin.html");
  else web.loadUrl("file:///android_asset/index.html");
 }
 @Override protected void onDestroy(){if(web!=null){web.removeJavascriptInterface("AndroidApps");web.destroy();web=null;}super.onDestroy();}
 @Override public void onBackPressed(){if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
}