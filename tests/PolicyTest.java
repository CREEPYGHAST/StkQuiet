package io.github.creepyghast.stkquiet;
public class PolicyTest {
  static void check(boolean b){if(!b)throw new AssertionError();}
  public static void main(String[] args){
    Policy p=Policy.defaults();
    check(p.blockText("【中国移动】温馨提醒：尊敬的客户，您的月话费账单已送达，请点击‘确定’进行查询。"));
    check(!p.blockText("中国移动：请输入 PIN")); check(!p.blockText(null));
    check(p.quietTone(false)); check(!p.quietTone(true));
    check(!p.blockFlash("com.android.mms","com.android.mms.ui.ClassZeroActivity",true));
    Policy a=new Policy(true,true,true,true,false,true,true,false);
    check(a.blockText("其他 STK 文本"));check(a.quietTone(true));
    check(a.blockFlash("com.android.mms","com.android.mms.ui.ClassZeroActivity",true));
    check(!a.blockFlash("com.android.mms","com.android.mms.ui.ComposeMessageActivity",true));
    check(!a.blockFlash("com.android.mms","com.android.mms.ui.ClassZeroActivity",false));
    check(!Policy.off().quietTone(false));check(!Policy.off().blockText("中国移动话费账单查询"));
    System.out.println("13 policy checks passed");
  }
}
