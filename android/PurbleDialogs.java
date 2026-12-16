package org.popcap.bridge;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.util.concurrent.CountDownLatch;

/** Touch UI for the original Win32 task dialogs. The guest supplies every
 * localized label and command ID. Only an explicit user action selects one.
 * Recycle on activity destruction so no guest thread is left waiting. */
final class PurbleDialogs {
    private static volatile WeakReference<GameActivity> host = new WeakReference<GameActivity>(null);
    private static Session active;
    private PurbleDialogs() {}
    static void attach(GameActivity activity) { host=new WeakReference<GameActivity>(activity); }
    static void detach(GameActivity activity) {
        if(host.get()!=activity)return;
        host.clear();
        if(active!=null)active.finish(null);
    }
    static int[] ask(final int[] ids, final String[] text) {
        final GameActivity activity=host.get();
        if(activity==null || Looper.myLooper()==Looper.getMainLooper() ||
                ids==null || text==null || ids.length<6 || text.length!=ids.length+1 ||
                ids[0]<1 || ids[1]<0 || ids[0]+ids[1]+5!=ids.length)return null;
        final Session task=new Session(activity,ids,text);
        activity.runOnUiThread(new Runnable(){public void run(){
            try { task.open(); } catch (RuntimeException unavailable) { task.finish(null); }
        }});
        try { task.done.await(); }
        catch(InterruptedException interrupted) {
            activity.runOnUiThread(new Runnable(){public void run(){task.finish(null);}});
            Thread.currentThread().interrupt();return null;
        }
        return task.result;
    }
    private static String label(String s) {
        if(s==null)return "";
        return s.replace("&&","\u0001").replace("&","").replace('\u0001','&').trim();
    }
    private static final class Session {
        final GameActivity activity;
        final int[] ids;
        final String[] text;
        final CountDownLatch done=new CountDownLatch(1);
        AlertDialog dialog;CheckBox verify;RadioGroup radios;int[] result;
        Session(GameActivity a,int[] i,String[] s){activity=a;ids=i;text=s;}
        void finish(int[] answer){
            if(done.getCount()==0)return;
            result=answer;
            if(active==this)active=null;
            done.countDown();
            if(dialog!=null && dialog.isShowing())dialog.dismiss();
        }
        void choose(int id){
            final int checked=radios==null ? -1 : radios.getCheckedRadioButtonId();
            int radio=checked>0 && checked<=ids[1] ? ids[5+ids[0]+checked-1] : 0;
            finish(new int[]{id,radio,verify!=null&&verify.isChecked()?1:0});
        }
        int dp(int amount){return Math.round(activity.getResources().getDisplayMetrics().density*amount);}
        void paragraph(LinearLayout list,String value,boolean bold) {
            if(label(value).length()==0)return;
            TextView note=new TextView(activity);note.setText(label(value));note.setTextSize(bold?18:15);
            if(bold)note.setTypeface(Typeface.DEFAULT_BOLD);
            note.setPadding(dp(4),dp(6),dp(4),dp(8));list.addView(note);
        }
        void open(){
            if(host.get()!=activity || activity.isFinishing() || activity.isDestroyed() || active!=null){
                finish(null);return;
            }
            active=this;
            ScrollView scroller=new ScrollView(activity);
            LinearLayout list=new LinearLayout(activity);list.setOrientation(LinearLayout.VERTICAL);
            list.setPadding(dp(18),dp(8),dp(18),dp(14));scroller.addView(list);
            paragraph(list,text[1],true);paragraph(list,text[2],false);paragraph(list,text[4],false);
            int buttons=ids[0],choices=ids[1];
            if(choices>0){
                radios=new RadioGroup(activity);list.addView(radios);
                for(int i=0;i<choices;i++){
                    RadioButton radio=new RadioButton(activity);radio.setId(i+1);
                    radio.setText(label(text[6+buttons+i]));radios.addView(radio);
                    if(ids[5+buttons+i]==ids[3] || (i==0&&ids[3]==0&&(ids[2]&0x4000)==0))
                        radios.check(i+1);
                }
            }
            if(label(text[3]).length()>0){
                verify=new CheckBox(activity);verify.setText(label(text[3]));verify.setChecked((ids[2]&0x100)!=0);
                list.addView(verify);
            }
            boolean cancel=(ids[2]&8)!=0;
            for(int i=0;i<buttons;i++){
                final int command=ids[5+i];
                if(command==2)cancel=true;
                Button b=new Button(activity);
                b.setText(label(text[6+i]));b.setAllCaps(false);b.setMinHeight(dp(48));
                b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
                b.setOnClickListener(new View.OnClickListener(){public void onClick(View view){choose(command);}});
                list.addView(b);
            }
            paragraph(list,text[5],false);
            AlertDialog.Builder builder=new AlertDialog.Builder(activity).setView(scroller).setCancelable(cancel);
            if(label(text[0]).length()>0)builder.setTitle(label(text[0]));
            if(cancel)builder.setOnCancelListener(new DialogInterface.OnCancelListener(){
                public void onCancel(DialogInterface ignored){choose(2);}
            });
            dialog=builder.create();dialog.setCanceledOnTouchOutside(false);dialog.show();
            if(dialog.getWindow()!=null)GameActivity.hidePointer(dialog.getWindow().getDecorView());
        }
    }
}
