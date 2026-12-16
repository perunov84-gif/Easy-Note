package com.ap.easynote;
import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.webkit.*;
import android.content.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import android.util.Base64;
public class Main extends Activity {
 WebView web;
 static boolean launched;
 public void onCreate(Bundle b){
  super.onCreate(b);
  FrameLayout root=new FrameLayout(this);
  root.setBackgroundColor(0xff000000);
  root.setOnApplyWindowInsetsListener((v,i)->{
   v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i.consumeSystemWindowInsets();
  });
  setContentView(root);
  web=new WebView(this);
  web.setBackgroundColor(0xff000000);
  web.getSettings().setJavaScriptEnabled(true);
  web.getSettings().setAllowFileAccess(false);
  web.getSettings().setAllowContentAccess(false);
  web.setWebChromeClient(new WebChromeClient());web.setWebViewClient(new WebViewClient(){public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}});
  web.addJavascriptInterface(new Bridge(),"Native");
  root.addView(web);
  if(!launched){
   launched=true;
   ImageView logo=new ImageView(this);
   logo.setBackgroundColor(0xff000000);
   logo.setImageResource(R.drawable.ap);
   logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
   root.addView(logo);
   root.addOnLayoutChangeListener((v,l,t,r,bt,ol,ot,or,ob)->{
    int pad=Math.max(0,(v.getWidth()-Math.min((int)(v.getWidth()*.62f),(int)(340*getResources().getDisplayMetrics().density)))/2);
    logo.setPadding(pad,0,pad,0);
   });
   web.setVisibility(View.INVISIBLE);
   logo.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
    public boolean onPreDraw(){logo.getViewTreeObserver().removeOnPreDrawListener(this);
     logo.postOnAnimation(()->logo.postDelayed(()->{web.setVisibility(View.VISIBLE);root.removeView(logo);},1000));return true;}
   });
  }
  web.loadUrl("file:///android_asset/index.html");
 }
 public void onBackPressed(){web.evaluateJavascript("back()",null);}
 public class Bridge {
  @JavascriptInterface public String read(){return getSharedPreferences("notes",0).getString("data","{}");}
  @JavascriptInterface public boolean save(String data){return getSharedPreferences("notes",0).edit().putString("data",data).commit();}
  @JavascriptInterface public void exit(){runOnUiThread(()->moveTaskToBack(true));}
  @JavascriptInterface public void share(String s){runOnUiThread(()->startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,s),"Поделиться")));}
  @JavascriptInterface public String crypt(String data,String password,boolean encrypt){
   try{
    byte[] salt=new byte[16],iv=new byte[12],bytes;
    if(encrypt){new SecureRandom().nextBytes(salt);new SecureRandom().nextBytes(iv);bytes=data.getBytes("UTF-8");}
    else{String[] parts=data.split(":");salt=Base64.decode(parts[0],2);iv=Base64.decode(parts[1],2);bytes=Base64.decode(parts[2],2);}
    byte[] key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(password.toCharArray(),salt,120000,256)).getEncoded();
    Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
    c.init(encrypt?1:2,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
    byte[] result=c.doFinal(bytes);
    return encrypt?Base64.encodeToString(salt,2)+":"+Base64.encodeToString(iv,2)+":"+Base64.encodeToString(result,2):new String(result,"UTF-8");
   }catch(Exception e){return "";}
  }
 }
}

