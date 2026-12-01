package com.flightlookup.opera;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.SslErrorHandler;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    private static final String HOST="opera.egyptair.com";
    private static final String REPORT_PATH="/FleetWatchReports/KKSTS.aspx";
    private static final String REPORT="https://"+HOST+REPORT_PATH;
    private static final int NAVY=Color.rgb(16,43,70), TEAL=Color.rgb(8,127,140),
        BG=Color.rgb(242,246,250), MUTED=Color.rgb(92,111,128), LINE=Color.rgb(220,231,240);
    private enum Phase { IDLE, PREPARE, WAIT_RESULT }
    private Phase phase=Phase.IDLE;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ArrayList<String[]> flights=new ArrayList<>();
    private Calendar chosen=Calendar.getInstance(TimeZone.getTimeZone("Africa/Cairo"));
    private String requestedStation="", requestedDate="", requestedFullDate="", script, loginScript;
    private int request=0, pageEpoch=0;
    private boolean newSearchTried=false, attemptedLogin=false;
    private FrameLayout root;
    private LinearLayout main;
    private EditText station;
    private TextView status, dateButton, count;
    private Button search, cancel;
    private ProgressBar progress;
    private ListView list;
    private FlightAdapter adapter;
    private WebView web;
    private final Runnable timeout=()->{ if(phase!=Phase.IDLE) fail("OPERA did not respond in time. Check your connection and try again."); };

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        // Do not let report values or sign-in screen appear in screenshots or recent-app previews.
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(NAVY);
        getWindow().setNavigationBarColor(BG);
        script=asset("report.js");loginScript=asset("login.js");
        root=new FrameLayout(this);
        root.setBackgroundColor(BG);
        main=vertical();
        main.setPadding(0,0,0,dp(8));
        // Insets keep controls clear of the status and navigation bars on Android 15+.
        root.setOnApplyWindowInsetsListener((v,i)->{
            if(android.os.Build.VERSION.SDK_INT>=30) {
                android.graphics.Insets bars=i.getInsets(android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.displayCutout());
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            }
            return i;
        });
        root.addView(main,new FrameLayout.LayoutParams(-1,-1));
        setContentView(root);
        buildUi();
        buildWeb();
        if(saved!=null){
            station.setText(saved.getString("station","CAI"));
            chosen.setTimeInMillis(saved.getLong("date",chosen.getTimeInMillis()));
            updateDate();
        }
    }
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView label(String value,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private GradientDrawable surface(int color,int radius,boolean border){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));
        if(border)d.setStroke(dp(1),LINE);return d;
    }
    private void gap(LinearLayout l,int h){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    private void padding(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    private Button btn(String title,int bg,int fg){
        Button b=new Button(this);b.setText(title);b.setTextColor(fg);b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setTextSize(15);b.setBackground(surface(bg,12,false));
        b.setMinHeight(dp(46));return b;
    }
    private String dateFormat(String pattern){SimpleDateFormat f=new SimpleDateFormat(pattern,Locale.US);f.setTimeZone(chosen.getTimeZone());return f.format(chosen.getTime());}
    private void updateDate(){dateButton.setText(dateFormat("dd MMM yyyy"));}
    private void buildUi(){
        LinearLayout heading=vertical();heading.setBackgroundColor(NAVY);padding(heading,20,18);
        TextView small=label("FLIGHT OPERATIONS  /  OPERA",11,0xff9EDAD8,true);heading.addView(small);
        gap(heading,5);heading.addView(label("Flight Lookup",28,Color.WHITE,true));
        heading.addView(label("Departure report • Booked PAX",13,0xffC6D7E5,false));
        main.addView(heading,new LinearLayout.LayoutParams(-1,-2));

        LinearLayout card=vertical();card.setBackground(surface(Color.WHITE,16,true));padding(card,16,16);
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.setMargins(dp(16),dp(16),dp(16),dp(8));main.addView(card,cp);
        LinearLayout inputs=horizontal();
        LinearLayout s=vertical();s.addView(label("STATION",12,MUTED,true));
        station=new EditText(this);station.setSingleLine(true);station.setTextSize(20);
        station.setHint("CAI");station.setText("CAI");station.setTextColor(NAVY);
        station.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        station.setFilters(new InputFilter[]{new InputFilter.AllCaps(),new InputFilter.LengthFilter(3)});
        station.setBackground(surface(BG,10,true));padding(station,13,9);
        gap(s,5);s.addView(station,new LinearLayout.LayoutParams(-1,dp(52)));
        LinearLayout.LayoutParams sx=new LinearLayout.LayoutParams(0,-2,0.8f);sx.setMargins(0,0,dp(10),0);inputs.addView(s,sx);
        LinearLayout d=vertical();d.addView(label("DATE",12,MUTED,true));
        dateButton=label("",17,NAVY,true);dateButton.setGravity(Gravity.CENTER_VERTICAL);
        dateButton.setBackground(surface(BG,10,true));padding(dateButton,12,9);updateDate();
        dateButton.setFocusable(true);dateButton.setContentDescription("Select departure date");
        dateButton.setOnClickListener(v->new DatePickerDialog(this,(p,y,m,day)->{chosen.set(y,m,day);updateDate();},
                chosen.get(Calendar.YEAR),chosen.get(Calendar.MONTH),chosen.get(Calendar.DAY_OF_MONTH)).show());
        gap(d,5);d.addView(dateButton,new LinearLayout.LayoutParams(-1,dp(52)));
        inputs.addView(d,new LinearLayout.LayoutParams(0,-2,1.2f));card.addView(inputs);
        gap(card,12);search=btn("Get flights",TEAL,Color.WHITE);card.addView(search,new LinearLayout.LayoutParams(-1,dp(48)));search.setOnClickListener(v->fetch());
        gap(card,8);TextView defaults=label("✓ Display Booked PAX  •  Local time  •  All flights",11,TEAL,false);card.addView(defaults);
        LinearLayout resultTop=horizontal();padding(resultTop,16,5);
        count=label("Results",17,NAVY,true);resultTop.addView(count,new LinearLayout.LayoutParams(0,-2,1));
        cancel=btn("Cancel",0xffE6EDF3,NAVY);cancel.setVisibility(View.GONE);
        resultTop.addView(cancel,new LinearLayout.LayoutParams(dp(90),dp(40)));cancel.setOnClickListener(v->cancelSearch());
        main.addView(resultTop);
        status=label("Choose a station and date to retrieve the live report.",13,MUTED,false);
        padding(status,16,5);main.addView(status);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setIndeterminate(true);progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,dp(4));pp.setMargins(dp(16),dp(3),dp(16),dp(4));main.addView(progress,pp);
        LinearLayout tableHead=tableRow(new String[]{"STD","REG","Booked"},true,0);
        LinearLayout.LayoutParams th=new LinearLayout.LayoutParams(-1,dp(42));th.setMargins(dp(16),dp(5),dp(16),0);main.addView(tableHead,th);
        list=new ListView(this);list.setDivider(null);list.setCacheColorHint(Color.TRANSPARENT);
        adapter=new FlightAdapter();list.setAdapter(adapter);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,0,1);lp.setMargins(dp(16),0,dp(16),0);main.addView(list,lp);
        LinearLayout foot=horizontal();padding(foot,16,7);
        TextView disclaimer=label("Live OPERA data • Authorized use only",11,MUTED,false);foot.addView(disclaimer,new LinearLayout.LayoutParams(0,-2,1));
        TextView logout=label("Reset session",12,TEAL,true);padding(logout,8,7);logout.setOnClickListener(v->signOut());logout.setFocusable(true);foot.addView(logout);
        main.addView(foot);
    }
    private LinearLayout tableRow(String[] values,boolean header,int index){
        LinearLayout row=horizontal();row.setBackgroundColor(header?NAVY:(index%2==0?Color.WHITE:0xffEAF2F7));
        float[] weights={0.8f,0.8f,1.4f};
        for(int i=0;i<3;i++){
            String shown=values[i].isEmpty()?"—":values[i];
            TextView cell=label(shown,header?13:16,header?Color.WHITE:NAVY,header||i==1);
            if(i==0)cell.setTypeface(Typeface.MONOSPACE,header?Typeface.BOLD:Typeface.NORMAL);
            cell.setGravity(Gravity.CENTER_VERTICAL);padding(cell,12,8);
            row.addView(cell,new LinearLayout.LayoutParams(0,-1,weights[i]));
        }
        row.setMinimumHeight(dp(header?42:48));return row;
    }
    private class FlightAdapter extends BaseAdapter{
        public int getCount(){return flights.size();}
        public Object getItem(int p){return flights.get(p);}
        public long getItemId(int p){return p;}
        public View getView(int p,View convert,ViewGroup parent){
            LinearLayout row=tableRow(flights.get(p),false,p);
            row.setLayoutParams(new AbsListView.LayoutParams(-1,dp(50)));return row;
        }
    }
    private String asset(String name){
        try(InputStream in=getAssets().open(name); ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
            return new String(out.toByteArray(),StandardCharsets.UTF_8);
        }catch(Exception ex){throw new IllegalStateException("Missing report adapter",ex);}
    }
    private void buildWeb(){
        // Keep the first-party WebView offscreen: all searches use the native UI.
        web=new WebView(this);
        web.setVisibility(View.INVISIBLE);
        root.addView(web,new FrameLayout.LayoutParams(-1,-1));
        WebView.setWebContentsDebuggingEnabled(false);
        WebSettings w=web.getSettings();w.setJavaScriptEnabled(true);w.setDomStorageEnabled(true);
        w.setAllowFileAccess(false);w.setAllowContentAccess(false);w.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        w.setCacheMode(WebSettings.LOAD_NO_CACHE);w.setBuiltInZoomControls(true);
        w.setDisplayZoomControls(false);w.setUseWideViewPort(true);w.setLoadWithOverviewMode(true);
        w.setSaveFormData(false);w.setSupportMultipleWindows(false);w.setJavaScriptCanOpenWindowsAutomatically(false);
        CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return r.isForMainFrame()&&!allowed(r.getUrl());}
            @Override public boolean shouldOverrideUrlLoading(WebView v,String url){return !allowed(Uri.parse(url));}
            @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){
                pageEpoch++;
                if(phase!=Phase.IDLE&&!allowed(Uri.parse(url))) {v.stopLoading();fail("Unexpected portal destination blocked.");}
            }
            @Override public void onPageFinished(WebView v,String url){
                if(phase==Phase.IDLE||!allowed(Uri.parse(url)))return;
                if(!url.equals(v.getUrl()))return;
                CookieManager.getInstance().flush();
                if(isLogin(url)){
                    phase=Phase.PREPARE;
                    if(attemptedLogin){
                        fail("OPERA did not accept automatic sign-in. Check credentials or account access.");
                        return;
                    }
                    attemptedLogin=true;
                    status.setText("Signing in to OPERA automatically…");
                    refreshTimeout();
                    autoLogin();
                    return;
                }
                if(!isReport(url)){fail("Unexpected portal page.");return;}
                refreshTimeout(); inspect();
            }
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){
                if(r.isForMainFrame()&&phase!=Phase.IDLE)fail("Could not connect to OPERA. Check your internet connection or company network.");
            }
            @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse response){
                if(r.isForMainFrame()&&phase!=Phase.IDLE)fail("OPERA returned HTTP "+response.getStatusCode()+". Try again later.");
            }
            @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){
                h.cancel();if(phase!=Phase.IDLE)fail("OPERA's secure connection could not be verified. No security warning was bypassed.");
            }
        });
    }
    private boolean allowed(Uri u){
        if(u==null||!"https".equalsIgnoreCase(u.getScheme())||!HOST.equalsIgnoreCase(u.getHost())||
                (u.getPort()!=-1&&u.getPort()!=443))return false;
        String p=u.getPath();return REPORT_PATH.equalsIgnoreCase(p)||"/login.aspx".equalsIgnoreCase(p);
    }
    private boolean isLogin(String url){return "/login.aspx".equalsIgnoreCase(Uri.parse(url).getPath());}
    private boolean isReport(String url){return REPORT_PATH.equalsIgnoreCase(Uri.parse(url).getPath());}
    private void refreshTimeout(){handler.removeCallbacks(timeout);handler.postDelayed(timeout,45000);}
    private void loading(boolean active){
        search.setEnabled(!active);station.setEnabled(!active);dateButton.setEnabled(!active);
        progress.setVisibility(active?View.VISIBLE:View.GONE);cancel.setVisibility(active?View.VISIBLE:View.GONE);
        search.setText(active?"Retrieving…":"Get flights");
    }
    private void fetch(){
        if(phase!=Phase.IDLE)return;
        String code=station.getText().toString().trim().toUpperCase(Locale.US);
        if(!code.matches("[A-Z]{3}")){station.setError("Enter a three-letter IATA station code");return;}
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(station.getWindowToken(),0);
        requestedStation=code;requestedDate=dateFormat("ddMMMyy").toUpperCase(Locale.US);
        requestedFullDate=dateFormat("ddMMMyyyy").toUpperCase(Locale.US);
        request++;newSearchTried=false;attemptedLogin=false;phase=Phase.PREPARE;
        flights.clear();adapter.notifyDataSetChanged();count.setText("Results");
        status.setText("Connecting to OPERA…");loading(true);refreshTimeout();web.loadUrl(REPORT);
    }
    interface ResultHandler{void handle(JSONObject object)throws Exception;}
    private void runScript(String action,ResultHandler callback){
        if(phase==Phase.IDLE||web.getUrl()==null||!allowed(Uri.parse(web.getUrl()))||!isReport(web.getUrl()))return;
        int id=request,epoch=pageEpoch;
        String expression=script+"("+JSONObject.quote(action)+","+JSONObject.quote(requestedStation)+","+JSONObject.quote(requestedDate)+","+JSONObject.quote(requestedFullDate)+")";
        web.evaluateJavascript(expression,raw->{
            if(id!=request||epoch!=pageEpoch||phase==Phase.IDLE)return;
            try{
                Object result=new JSONTokener(raw).nextValue();
                if(!(result instanceof String))throw new IllegalStateException("No response");
                callback.handle(new JSONObject((String)result));
            }catch(Exception ex){fail("The OPERA report could not be read. Its layout may have changed.");}
        });
    }
    private void autoLogin(){
        // Never send credentials to any origin or page other than this exact HTTPS login endpoint.
        String url=web.getUrl();
        if(phase!=Phase.PREPARE||url==null||!allowed(Uri.parse(url))||!isLogin(url)){
            fail("Unexpected login destination blocked.");return;
        }
        String returnTo=Uri.parse(url).getQueryParameter("ReturnUrl");
        if(returnTo!=null&&!REPORT_PATH.equalsIgnoreCase(returnTo)){
            fail("Unexpected login redirect blocked.");return;
        }
        final int id=request,epoch=pageEpoch;
        String expression=loginScript+"("+JSONObject.quote(PortalCredentials.USERNAME)+","+JSONObject.quote(PortalCredentials.PASSWORD)+")";
        web.evaluateJavascript(expression,raw->{
            if(id!=request||epoch!=pageEpoch||phase==Phase.IDLE)return;
            try{
                Object decoded=new JSONTokener(raw).nextValue();
                if(!(decoded instanceof String))throw new IllegalStateException("No response");
                JSONObject result=new JSONObject((String)decoded);
                if(!"submitted".equals(result.optString("kind")))
                    fail(result.optString("message","Automatic sign-in could not start."));
            }catch(Exception ex){fail("The OPERA login form could not be read.");}
        });
    }
    private void inspect(){
        runScript("inspect",o->{
            String kind=o.optString("kind");
            if(phase==Phase.PREPARE){
                if("form".equals(kind)){
                    phase=Phase.WAIT_RESULT;status.setText("Submitting station and date…");
                    runScript("submit",r->{if("error".equals(r.optString("kind")))fail(r.optString("message"));});
                    return;
                }
                if(!newSearchTried&&("result".equals(kind)||"stale".equals(kind)||"noTable".equals(kind)||"error".equals(kind))){
                    newSearchTried=true;runScript("newSearch",r->{if("error".equals(r.optString("kind")))fail(r.optString("message"));});
                    return;
                }
                fail("Could not find the OPERA station search form.");return;
            }
            if(!"result".equals(kind)){
                if("form".equals(kind))fail(o.optString("message").isEmpty()?"OPERA did not accept the search. Check station and date.":o.optString("message"));
                else if("noTable".equals(kind))fail("No flight table was returned for this search. Check the station and date in OPERA.");
                else if("stale".equals(kind))fail("OPERA returned a report for a different station or date. No rows were shown.");
                else fail(o.optString("message","Unexpected OPERA report format."));
                return;
            }
            JSONArray data=o.getJSONArray("rows");
            for(int i=0;i<data.length();i++){
                JSONArray r=data.getJSONArray(i);
                flights.add(new String[]{r.getString(0),r.getString(1),r.getString(2)});
            }
            adapter.notifyDataSetChanged();list.setSelection(0);
            count.setText(flights.size()+" flight"+(flights.size()==1?"":"s"));
            status.setText(requestedStation+"  •  "+dateFormat("dd MMM yyyy")+"  •  Local time");
            finishSearch();
        });
    }
    private void finishSearch(){
        phase=Phase.IDLE;handler.removeCallbacks(timeout);loading(false);
    }
    private void fail(String message){
        request++;phase=Phase.IDLE;web.stopLoading();flights.clear();adapter.notifyDataSetChanged();
        count.setText("Results unavailable");status.setText(message);finishSearch();web.loadUrl("about:blank");
    }
    private void cancelSearch(){
        request++;phase=Phase.IDLE;web.stopLoading();finishSearch();web.loadUrl("about:blank");status.setText("Search cancelled. You can try again.");
    }
    private void signOut(){
        new android.app.AlertDialog.Builder(this).setTitle("Reset OPERA session?")
                .setMessage("This clears the app's local OPERA session. The next search will sign in automatically.")
                .setNegativeButton("Cancel",null).setPositiveButton("Reset",(d,which)->{
                    cancelSearch();flights.clear();adapter.notifyDataSetChanged();count.setText("Results");
                    search.setEnabled(false);
                    web.loadUrl("about:blank");web.clearCache(true);
                    CookieManager.getInstance().removeAllCookies(ok->{CookieManager.getInstance().flush();search.setEnabled(true);status.setText("Session reset. The next search will sign in automatically.");});
                }).show();
    }
    @Override public void onBackPressed(){if(phase!=Phase.IDLE)cancelSearch();else super.onBackPressed();}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("station",station.getText().toString());b.putLong("date",chosen.getTimeInMillis());}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);request++;phase=Phase.IDLE;if(web!=null){web.stopLoading();web.destroy();}super.onDestroy();}
}
