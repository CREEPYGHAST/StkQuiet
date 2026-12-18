package io.github.creepyghast.stkquiet;

import android.app.Activity;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.widget.*;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;
import java.lang.ref.WeakReference;
import java.util.LinkedHashMap;
import java.util.Map;

public final class SettingsActivity extends Activity {
    private static volatile XposedService service;
    private static volatile WeakReference<SettingsActivity> active=new WeakReference<>(null);
    private static boolean registered;
    private final Map<String,Switch> switches=new LinkedHashMap<>();
    private SharedPreferences prefs;
    private TextView status;
    private Button save;
    private boolean dirty;
    private static synchronized void connect() {
        if(registered) return;
        registered=true;
        XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener(){
            @Override public void onServiceBind(XposedService s) { service=s; notifyActivity(); }
            @Override public void onServiceDied(XposedService s) { if(service==s){service=null;notifyActivity();} }
        });
    }
    private static void notifyActivity(){
        SettingsActivity a=active.get();
        if(a!=null) a.runOnUiThread(()->{if(!a.isDestroyed()&&active.get()==a)a.bind();});
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void line(LinearLayout l,String t,int size){TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setPadding(0,dp(8),0,dp(8));l.addView(v);}
    private void add(LinearLayout l,String key,String label,String desc,boolean initial){
        Switch s=new Switch(this);s.setText(label);s.setTextSize(17);s.setPadding(0,dp(9),0,dp(4));s.setChecked(initial);s.setEnabled(false);l.addView(s);
        line(l,desc,14);switches.put(key,s);
        s.setOnCheckedChangeListener((b,v)->{if(prefs!=null)dirty=true;});
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        ScrollView scroll=new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(22),dp(24),dp(22),dp(24));scroll.addView(l);setContentView(scroll);
        line(l,getString(R.string.app_name),27);line(l,"API 102 · 按事件拦截 · 无轮询",14);
        status=new TextView(this);status.setPadding(0,dp(10),0,dp(10));l.addView(status);
        add(l,Policy.ENABLE,"总开关","关闭后所有操作放行。",true);
        add(l,Policy.TEXT,"拦截 STK 文本弹窗","默认匹配中国移动话费账单查询提示。",true);
        add(l,Policy.ALL_TEXT,"扩大至全部非空 STK 文本","可能隐藏合法 SIM 业务提示；仅在确有需要时开启。",false);
        add(l,Policy.VIBRATE,"屏蔽 STK 强制振动","默认仅拦截无界面的 PLAY_TONE 指令。",true);
        add(l,Policy.SOUND,"屏蔽 STK 提示音","保留原 STK 结束定时器和响应。",true);
        add(l,Policy.ALL_TONE,"扩大至带界面的 PLAY_TONE","可能静音正常 SIM 菜单的提示音和振动。",false);
        add(l,Policy.FLASH,"拦截真正的 0 级短信","可能丢失合法闪信。开启后需重启手机，与 STK 独立。",false);
        add(l,Policy.DEBUG,"调试事件日志","仅记录拦截类型；不记录短信内容、号码或时间统计。",false);
        save=new Button(this);save.setText(R.string.save);save.setEnabled(false);l.addView(save);save.setOnClickListener(v->save());
        line(l,"保存后建议重启手机，确保电话共享进程和短信进程重新加载配置。框架连接成功仅代表配置通道可用，不代表 Hook 已在目标进程验证。",14);
        line(l,"请保持系统组件启用。作用域只选 SIM 卡工具包和短信，无需勾选电话或系统框架。",14);
        active=new WeakReference<>(this);connect();bind();
    }
    @Override protected void onResume(){super.onResume();active=new WeakReference<>(this);if(!dirty)bind();}
    @Override protected void onDestroy(){if(active.get()==this)active=new WeakReference<>(null);super.onDestroy();}
    private void bind(){
        XposedService s=service; prefs=null;
        for(Switch sw:switches.values())sw.setEnabled(false);save.setEnabled(false);
        if(s==null){status.setText(R.string.waiting);return;}
        try{
            int api=s.getApiVersion();
            if(api<102){status.setText(R.string.too_old);return;}
            prefs=s.getRemotePreferences(Policy.GROUP);
            if(!dirty){Policy d=Policy.defaults();boolean[] values={d.enabled,d.text,d.allText,d.vibrate,d.sound,d.allTone,d.flash,d.debug};int i=0;
                for(Map.Entry<String,Switch> e:switches.entrySet())e.getValue().setChecked(prefs.getBoolean(e.getKey(),values[i++]));dirty=false;}
            for(Switch sw:switches.values())sw.setEnabled(true);save.setEnabled(true);
            status.setText(getString(R.string.connected,api));
        }catch(RuntimeException e){prefs=null;status.setText(getString(R.string.read_failed,e.getClass().getSimpleName()));}
    }
    private void save(){
        if(prefs==null)return;
        try{
            SharedPreferences.Editor editor=prefs.edit();
            for(Map.Entry<String,Switch> e:switches.entrySet())editor.putBoolean(e.getKey(),e.getValue().isChecked());
            if(editor.commit()){dirty=false;status.setText(R.string.saved);}
            else status.setText(R.string.retry);
        }catch(RuntimeException e){status.setText(getString(R.string.save_failed,e.getClass().getSimpleName()));}
    }
}
