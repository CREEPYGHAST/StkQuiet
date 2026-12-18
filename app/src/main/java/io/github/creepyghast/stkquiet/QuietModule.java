package io.github.creepyghast.stkquiet;

import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Vibrator;
import android.os.Message;
import android.util.Log;
import io.github.libxposed.api.XposedModule;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

public final class QuietModule extends XposedModule {
    private static final String TAG="StkQuiet";
    private volatile Policy config=Policy.off();
    // Strong references: some SharedPreferences implementations keep listeners weakly.
    private SharedPreferences prefs;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,k)->refresh(p);
    private volatile String process;
    private static final class ToneCall {
        final Policy policy;
        final Object service;
        ToneCall(Policy policy,Object service) { this.policy=policy; this.service=service; }
    }
    private final ThreadLocal<ToneCall> toneContext=new ThreadLocal<>();
    private final ThreadLocal<Boolean> inReceiver=new ThreadLocal<>();

    @Override public void onModuleLoaded(ModuleLoadedParam param) {
        process=param.getProcessName();
    }

    private void refresh(SharedPreferences p) {
        try { config=Preferences.read(p); }
        catch (RuntimeException e) { config=Policy.off(); }
    }
    private synchronized void initPrefs() {
        if (prefs!=null) return;
        try {
            prefs=getRemotePreferences(Policy.GROUP);
            prefs.registerOnSharedPreferenceChangeListener(listener);
            refresh(prefs);
        } catch (RuntimeException e) {
            config=Policy.off();
        }
    }
    @Override public synchronized void onPackageReady(PackageReadyParam param) {
        String pkg=param.getPackageName();
        // API 102 delivers one callback per package, including secondary packages.
        boolean stk="com.android.stk".equals(pkg) &&
                ("com.android.phone".equals(process) || pkg.equals(process));
        boolean sms="com.android.mms".equals(pkg) && pkg.equals(process);
        if (!stk && !sms) return;
        initPrefs();
        ClassLoader cl=param.getClassLoader();
        if (stk) {
            install("STK text",()->installText(cl));
            install("STK tone",()->installTone(cl));
        }
        if (sms && config.flash) install("Class 0 SMS",()->installFlash(cl));
    }
    private interface Setup { void run() throws ReflectiveOperationException; }
    private void install(String name, Setup setup) {
        try { setup.run(); if(config.debug) log(Log.INFO,TAG,name+" hook installed"); }
        catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if(config.debug) log(Log.ERROR,TAG,name+" unavailable: "+e.getClass().getSimpleName());
        }
    }
    private static Class<?> type(ClassLoader cl,String name) throws ClassNotFoundException {
        return Class.forName(name,false,cl);
    }
    private static Method method(Class<?> c,String n,Class<?>... params) throws NoSuchMethodException {
        return c.getDeclaredMethod(n,params);
    }
    private static Field field(Class<?> c,String n) throws NoSuchFieldException {
        Field f=c.getDeclaredField(n); f.setAccessible(true); return f;
    }
    private void event(Policy p,String name) { if(p.debug) log(Log.INFO,TAG,"Blocked: "+name); }
    private void deopt(Method m) {
        if(!deoptimize(m) && config.debug) log(Log.WARN,TAG,"Deoptimization not confirmed: "+m.getName());
    }
    private void installText(ClassLoader cl) throws ReflectiveOperationException {
        Class<?> svc=type(cl,"com.android.stk.StkAppService");
        Class<?> impl=type(cl,"com.android.stk.MiStkStubImpl");
        Class<?> text=type(cl,"com.android.internal.telephony.cat.TextMessage");
        Field msg=field(text,"text"), responseNeeded=field(text,"responseNeeded"), service=field(impl,"mStkAppService");
        Field count=field(svc,"mSimCount");
        Method send=method(svc,"sendResponse",int.class,int.class,boolean.class);
        send.setAccessible(true);
        Method launch=method(impl,"launchTextDialog",Intent.class,int.class,text);
        Method caller=method(svc,"launchTextDialog",int.class);
        if(launch.getReturnType()!=boolean.class || send.getReturnType()!=void.class ||
                !java.lang.reflect.Modifier.isStatic(service.getModifiers()))
            throw new NoSuchMethodException("Unexpected STK dialog ABI");
        hook(launch).setId("stk_text").intercept(chain->{
            Policy p=config;
            if (!p.enabled || !p.text) return chain.proceed();
            Object message=chain.getArg(2);
            if (message==null || !(chain.getArg(0) instanceof Intent intent) ||
                    !(chain.getArg(1) instanceof Integer slot) || slot<0) return chain.proceed();
            ComponentName c=intent.getComponent();
            if(c==null || !"com.android.stk".equals(c.getPackageName()) ||
                    !"com.android.stk.StkDialogActivity".equals(c.getClassName()) ||
                    intent.getIntExtra("SLOT_ID",-1)!=slot) return chain.proceed();
            // Never call proceed() inside a reflection catch: the OEM method may throw too.
            boolean handled=false;
            try {
                Object target=service.get(null);
                if(svc.isInstance(target) && slot<count.getInt(target) && p.blockText((String)msg.get(message))) {
                    // OEM automatic acknowledgement or Cancel, never accept a confirmation.
                    send.invoke(target,13,slot,!responseNeeded.getBoolean(message));
                    handled=true;
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                if(p.debug) log(Log.WARN,TAG,"STK response unavailable");
            }
            if(!handled) return chain.proceed();
            event(p,"DISPLAY_TEXT");
            return true;
        });
        deopt(caller);
    }
    private void installTone(ClassLoader cl) throws ReflectiveOperationException {
        Class<?> svc=type(cl,"com.android.stk.StkAppService");
        Method play=method(svc,"playTone",boolean.class,int.class);
        Method caller=method(svc,"handlePlayTone",int.class);
        hook(play).setId("stk_tone_context").intercept(chain->{
            Policy p=config;
            ToneCall previous=toneContext.get();
            if(p.quietTone((Boolean)chain.getArg(0)))
                toneContext.set(new ToneCall(p,chain.getThisObject()));
            else if(previous!=null) toneContext.remove();
            else return chain.proceed();
            try { return chain.proceed(); }
            finally { if(previous==null) toneContext.remove(); else toneContext.set(previous); }
        });
        install("STK vibration",()->{
            Field vibrator=field(svc,"mVibrator");
            hook(method(Vibrator.class,"vibrate",long.class)).setId("stk_vibrate").intercept(chain->{
                ToneCall call=toneContext.get();
                if(call!=null && call.policy.vibrate && vibrator.get(call.service)==chain.getThisObject()) {
                    event(call.policy,"PLAY_TONE vibration"); return null;
                }
                return chain.proceed();
            });
        });
        install("STK sound",()->{
            Field owner=field(svc,"mTonePlayer");
            Method audio=method(type(cl,"com.android.stk.TonePlayer"),"play",
                    type(cl,"com.android.internal.telephony.cat.Tone"));
            if(audio.getReturnType()!=void.class) throw new NoSuchMethodException("TonePlayer.play");
            hook(audio).setId("stk_sound").intercept(chain->{
                ToneCall call=toneContext.get();
                if(call!=null && call.policy.sound && owner.get(call.service)==chain.getThisObject()) {
                    event(call.policy,"PLAY_TONE sound"); return null;
                }
                return chain.proceed();
            });
        });
        // Preserve original scheduling, OP_STOP_TONE, cancellation and terminal responses.
        deopt(play); deopt(caller);
    }
    private void installFlash(ClassLoader cl) throws ReflectiveOperationException {
        Class<?> receiver=type(cl,"com.android.mms.transaction.SmsReceiverService$f");
        Method caller=method(receiver,"handleMessage",Message.class);
        Method resolve=Intent.class.getDeclaredMethod("resolveActivity",PackageManager.class);
        hook(caller).setId("class_zero_receiver").intercept(chain->{
            if(!config.enabled || !config.flash || inReceiver.get()!=null) return chain.proceed();
            inReceiver.set(true);
            try { return chain.proceed(); }
            finally { inReceiver.remove(); }
        });
        hook(resolve).setId("class_zero_resolve").intercept(chain->{
            Policy p=config;
            if(!p.enabled || !p.flash || inReceiver.get()==null) return chain.proceed();
            Intent intent=(Intent)chain.getThisObject();
            ComponentName c=intent.getComponent();
            if(c!=null && "com.android.mms.ui.ClassZeroActivity".equals(c.getClassName()) &&
                    p.blockFlash(c.getPackageName(),c.getClassName(),
                        intent.hasExtra("pdu") && intent.hasExtra("pdus") && intent.hasExtra("sim_id"))) {
                // Uploaded receiver checks null and skips startActivity; no disabled component crash.
                event(p,"CLASS_0"); return null;
            }
            return chain.proceed();
        });
        deopt(caller);
    }
}
