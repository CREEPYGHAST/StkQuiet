package com.android.stk;
public class StkAppService {
    private int mSimCount=2;
    public TonePlayer mTonePlayer=new TonePlayer();
    public android.os.Vibrator mVibrator=new android.os.Vibrator();
    public int responses, slot, id;
    public boolean confirm, fail;
    private void handlePlayTone(int slot){}
    private void playTone(boolean dialog,int slot){}
    private void launchTextDialog(int slot){}
    protected void sendResponse(int id,int slot,boolean confirm) {
        if(fail) throw new IllegalStateException();
        responses++; this.slot=slot; this.id=id; this.confirm=confirm;
    }
}
