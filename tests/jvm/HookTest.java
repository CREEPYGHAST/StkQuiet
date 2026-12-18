package io.github.creepyghast.stkquiet;

import android.content.*;
import com.android.internal.telephony.cat.TextMessage;
import com.android.stk.*;
import io.github.libxposed.api.*;
import io.github.libxposed.api.XposedInterface.*;
import io.github.libxposed.api.XposedModuleInterface.*;
import java.lang.reflect.*;
import java.util.*;

// Host-only simulation. Use the released API jar and mock only the framework/Android environment.
public class HookTest {
    static int checks;
    static void check(boolean ok){checks++;if(!ok)throw new AssertionError("check "+checks);}
    static <T> T proxy(Class<T> c,InvocationHandler h){
        return c.cast(Proxy.newProxyInstance(HookTest.class.getClassLoader(),new Class<?>[]{c},h));
    }
    final Map<String,Hooker> hooks=new HashMap<>();
    final Map<String,Boolean> flags=new HashMap<>();
    SharedPreferences.OnSharedPreferenceChangeListener listener;
    SharedPreferences prefs;
    QuietModule module=new QuietModule();
    int logs;
    HookTest(String process,boolean flash){
        flags.put(Policy.FLASH,flash);
        prefs=proxy(SharedPreferences.class,(o,m,a)->switch(m.getName()){
            case "registerOnSharedPreferenceChangeListener" -> {listener=(SharedPreferences.OnSharedPreferenceChangeListener)a[0];yield null;}
            case "getBoolean" -> flags.getOrDefault(a[0],(Boolean)a[1]);
            default -> throw new AssertionError(m);
        });
        XposedInterface framework=proxy(XposedInterface.class,(o,m,a)->switch(m.getName()){
            case "hook" -> proxy(HookBuilder.class,new InvocationHandler(){
                String id;
                public Object invoke(Object b,Method method,Object[] args){
                    if(method.getName().equals("setId")){id=(String)args[0];return b;}
                    if(method.getName().equals("intercept")){hooks.put(id,(Hooker)args[0]);return null;}
                    throw new AssertionError(method);
                }
            });
            case "deoptimize" -> true;
            case "getRemotePreferences" -> prefs;
            case "log" -> {logs++;yield null;}
            default -> throw new AssertionError(m);
        });
        module.attachFramework(framework,()->{});
        module.onModuleLoaded(proxy(ModuleLoadedParam.class,(o,m,a)->process));
    }
    void ready(String name){
        module.onPackageReady(proxy(PackageReadyParam.class,(o,m,a)->switch(m.getName()){
            case "getPackageName" -> name;
            case "getClassLoader" -> getClass().getClassLoader();
            case "isFirstPackage" -> false;
            default -> throw new AssertionError(m);
        }));
    }
    void set(String key,boolean value){flags.put(key,value);listener.onSharedPreferenceChanged(prefs,key);}
    interface Next {Object call() throws Throwable;}
    Object call(String id,Object target,Next next,Object... args)throws Throwable{
        return hooks.get(id).intercept(proxy(Chain.class,(o,m,a)->switch(m.getName()){
            case "getThisObject" -> target;
            case "getArg" -> args[(int)a[0]];
            case "proceed" -> next.call();
            default -> throw new AssertionError(m);
        }));
    }
    static final Next PASS=()->"pass";
    static final Next STOP=()->{throw new AssertionError("unexpected proceed");};
    static void pass(Object result){check("pass".equals(result));}
    public static void main(String[] args)throws Throwable{
        var h=new HookTest("com.android.phone",false);
        h.ready("com.android.phone");check(h.hooks.isEmpty() && h.listener==null);
        h.ready("com.android.stk");check(h.hooks.size()==4);
        var svc=new StkAppService();MiStkStubImpl.mStkAppService=svc;
        Intent d=new Intent();d.component=new ComponentName("com.android.stk","com.android.stk.StkDialogActivity");
        TextMessage msg=new TextMessage();msg.text="中国移动话费账单查询";msg.responseNeeded=true;
        d.slot=1;
        check(Boolean.TRUE.equals(h.call("stk_text",null,STOP,d,1,msg)));
        check(svc.responses==1 && svc.slot==1 && svc.id==13 && !svc.confirm);
        msg.responseNeeded=false;h.call("stk_text",null,STOP,d,1,msg);check(svc.responses==2 && svc.confirm);
        pass(h.call("stk_text",null,PASS,d,0,msg));
        d.slot=2;pass(h.call("stk_text",null,PASS,d,2,msg));d.slot=1;
        svc.fail=true;pass(h.call("stk_text",null,PASS,d,1,msg));svc.fail=false;
        msg.text="中国移动 SIM 菜单";
        int[] count={0};
        try {h.call("stk_text",null,()->{count[0]++;throw new ClassCastException();},d,1,msg);throw new AssertionError();}
        catch(ClassCastException expected){check(count[0]==1 && svc.responses==2);}
        h.set(Policy.ALL_TEXT,true);h.call("stk_text",null,STOP,d,1,msg);check(svc.responses==3);
        pass(h.call("stk_vibrate",svc.mVibrator,PASS));
        pass(h.call("stk_tone_context",svc,()->{
            check(h.call("stk_vibrate",svc.mVibrator,STOP)==null);
            check(h.call("stk_sound",svc.mTonePlayer,STOP)==null);
            pass(h.call("stk_vibrate",new android.os.Vibrator(),PASS));
            pass(h.call("stk_sound",new TonePlayer(),PASS));
            pass(h.call("stk_tone_context",svc,()->h.call("stk_vibrate",svc.mVibrator,PASS),true,0));
            check(h.call("stk_vibrate",svc.mVibrator,STOP)==null);
            return "pass";
        },false,0));
        try {h.call("stk_tone_context",svc,()->{throw new IllegalArgumentException();},false,0);throw new AssertionError();}
        catch(IllegalArgumentException expected){pass(h.call("stk_sound",svc.mTonePlayer,PASS));}
        h.set(Policy.SOUND,false);
        pass(h.call("stk_tone_context",svc,()->h.call("stk_sound",svc.mTonePlayer,PASS),false,1));
        h.set(Policy.ENABLE,false);pass(h.call("stk_text",null,PASS,d,1,msg));
        pass(h.call("stk_tone_context",svc,()->h.call("stk_vibrate",svc.mVibrator,PASS),false,0));
        var disabled=new HookTest("com.android.mms",false);disabled.ready("com.android.mms");check(disabled.hooks.isEmpty());
        var aux=new HookTest("com.android.mms:appcustom",true);aux.ready("com.android.mms");check(aux.hooks.isEmpty() && aux.listener==null);
        var sms=new HookTest("com.android.mms",true);sms.ready("com.android.mms");check(sms.hooks.size()==2);
        Intent i=new Intent();i.component=new ComponentName("com.android.mms","com.android.mms.ui.ClassZeroActivity");
        i.extras.addAll(List.of("pdu","pdus","sim_id"));
        pass(sms.call("class_zero_resolve",i,PASS));
        pass(sms.call("class_zero_receiver",null,()->{
            check(sms.call("class_zero_resolve",i,STOP)==null);
            i.extras.remove("pdu");pass(sms.call("class_zero_resolve",i,PASS));i.extras.add("pdu");
            i.component=new ComponentName("com.android.mms","com.android.mms.ui.ComposeMessageActivity");
            pass(sms.call("class_zero_resolve",i,PASS));return "pass";
        }));
        check(sms.logs==0 && h.logs==0 && disabled.logs==0);
        System.out.println(checks+" hook simulation checks passed");
    }
}
