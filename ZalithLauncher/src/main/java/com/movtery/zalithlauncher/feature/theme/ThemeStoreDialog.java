package com.movtery.zalithlauncher.feature.theme;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.movtery.zalithlauncher.R;

/** Complete-package Cloud Theme Store. Each character is installed as one validated ZIP. */
public final class ThemeStoreDialog {
    private ThemeStoreDialog() {}
    private static int dp(Activity a,int v){return Math.round(v*a.getResources().getDisplayMetrics().density);}

    public static void show(Activity activity){show(activity,ThemeManager.getStyle(activity));}
    public static void show(Activity activity,int initialTheme){build(activity,initialTheme,false);}

    private static java.lang.ref.WeakReference<Dialog> gate;

    /** First run: no theme is installed, so the vault stays open until one is downloaded and applied. */
    public static void showRequired(Activity activity){
        Dialog open=gate==null?null:gate.get();
        if(open!=null&&open.isShowing()&&open.getOwnerActivity()==activity)return;
        build(activity,0,true);
    }

    private static void build(Activity activity,int initialTheme,boolean required){
        if(activity==null||activity.isFinishing()||activity.isDestroyed())return;
        final Dialog dialog=new Dialog(activity,R.style.CustomDialogStyle);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root=new LinearLayout(activity);root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(activity,16),dp(activity,14),dp(activity,16),dp(activity,14));
        root.setBackground(ScreenThemeHelper.glassCard(activity,ThemeManager.ACCENTS[Math.max(0,Math.min(7,initialTheme))],18,true));
        TextView title=new TextView(activity);title.setText("CLOUD THEME VAULT");title.setTextColor(Color.WHITE);title.setTextSize(19);title.setTypeface(Typeface.DEFAULT_BOLD);root.addView(title);
        TextView sub=new TextView(activity);sub.setText("Download a complete character identity: main background, sidebar, welcome, version, account and picture.");sub.setTextColor(0xBFFFFFFF);sub.setTextSize(11);sub.setPadding(0,dp(activity,5),0,dp(activity,10));root.addView(sub);
        ScrollView scroll=new ScrollView(activity);LinearLayout list=new LinearLayout(activity);list.setOrientation(LinearLayout.VERTICAL);scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));
        final Runnable[] render=new Runnable[1];
        render[0]=()->{
            list.removeAllViews();
            for(int i=0;i<ThemeManager.NAMES.length;i++){
                final int index=i;int accent=ThemeManager.ACCENTS[i];boolean installed=ThemePackageManager.isInstalled(activity,i);String url=ThemePackageManager.packageUrl(activity,i);
                LinearLayout card=new LinearLayout(activity);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(activity,12),dp(activity,10),dp(activity,12),dp(activity,10));
                GradientDrawable bg=new GradientDrawable();bg.setColor(0xB20B0710);bg.setCornerRadius(dp(activity,13));bg.setStroke(dp(activity,1),ScreenThemeHelper.alpha(accent,170));card.setBackground(bg);
                LinearLayout top=new LinearLayout(activity);top.setGravity(Gravity.CENTER_VERTICAL);
                TextView name=new TextView(activity);name.setText((i+1)+"  /  "+ThemeManager.NAMES[i]);name.setTextColor(Color.WHITE);name.setTextSize(14);name.setTypeface(Typeface.DEFAULT_BOLD);top.addView(name,new LinearLayout.LayoutParams(0,-2,1f));
                TextView status=new TextView(activity);status.setText(installed?"INSTALLED":(ThemePackageManager.isBundled(activity,index)?"INCLUDED":"NOT DOWNLOADED"));status.setTextColor(installed?0xFF65E6A1:0xFFFFC36B);status.setTextSize(9);status.setTypeface(Typeface.DEFAULT_BOLD);top.addView(status);card.addView(top);
                android.graphics.Bitmap art=preview(activity,ThemePackageManager.idsForThemes()[i]);
                if(art!=null){android.widget.ImageView picture=new android.widget.ImageView(activity);picture.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);picture.setImageBitmap(art);LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,dp(activity,110));pp.topMargin=dp(activity,8);card.addView(picture,pp);}
                String resolution=ThemePackageManager.resolutionLabel(activity,i);
                if(!resolution.isEmpty()){TextView quality=new TextView(activity);quality.setText(resolution);quality.setTextColor(0x99FFFFFF);quality.setTextSize(9);quality.setPadding(0,dp(activity,5),0,0);card.addView(quality);}

                TextView note=new TextView(activity);note.setText(installed?"Complete package ready · stored offline":(ThemePackageManager.isBundled(activity,i)?"Included in launcher · installs offline":(url.isEmpty()?"Package link not configured yet":"Package link configured · ready to download")));note.setTextColor(0xAFFFFFFF);note.setTextSize(10);note.setPadding(0,dp(activity,4),0,dp(activity,8));card.addView(note);
                LinearLayout actions=new LinearLayout(activity);actions.setGravity(Gravity.CENTER_VERTICAL);
                TextView primary=button(activity,installed?(ThemeManager.getStyle(activity)==i?"ACTIVE":"APPLY"):(ThemePackageManager.isBundled(activity,i)?"INSTALL":(url.isEmpty()?"ADD LINK":"DOWNLOAD PACKAGE")),accent,true);
                primary.setOnClickListener(v->{
                    if(installed){dialog.dismiss();ThemeManager.select(activity,index);return;}
                    if(!ThemePackageManager.isBundled(activity,index)&&ThemePackageManager.packageUrl(activity,index).isEmpty()){editUrl(activity,index,()->{render[0].run();});return;}
                    primary.setEnabled(false);primary.setText("DOWNLOADING…");ProgressBar bar=new ProgressBar(activity,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(100);bar.setProgress(0);card.addView(bar);
                    ThemePackageManager.download(activity,index,new ThemePackageManager.Listener(){
                        @Override public void onProgress(int p,String stage){bar.setProgress(p);primary.setText(stage.toUpperCase()+" "+p+"%");}
                        @Override public void onComplete(boolean ok,String message){if(!activity.isFinishing()&&!activity.isDestroyed()){Toast.makeText(activity,message,Toast.LENGTH_LONG).show();if(ok){dialog.dismiss();ThemeManager.select(activity,index);}else{primary.setEnabled(true);render[0].run();}}}
                    });
                });
                actions.addView(primary,new LinearLayout.LayoutParams(0,dp(activity,38),1f));
                TextView link=button(activity,"SET LINK",accent,false);LinearLayout.LayoutParams llp=new LinearLayout.LayoutParams(dp(activity,94),dp(activity,38));llp.setMarginStart(dp(activity,7));link.setOnClickListener(v->editUrl(activity,index,render[0]));actions.addView(link,llp);
                card.addView(actions);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.bottomMargin=dp(activity,8);list.addView(card,cp);
            }
        };
        render[0].run();
        TextView close=button(activity,"CLOSE",ThemeManager.ACCENTS[Math.max(0,Math.min(7,initialTheme))],false);LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(-1,dp(activity,40));clp.topMargin=dp(activity,8);close.setOnClickListener(v->dialog.dismiss());if(!required)root.addView(close,clp);
        dialog.setContentView(root);if(required){dialog.setCancelable(false);dialog.setOwnerActivity(activity);gate=new java.lang.ref.WeakReference<>(dialog);}Window w=dialog.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.setLayout(Math.min(dp(activity,560),(int)(activity.getResources().getDisplayMetrics().widthPixels*.94f)),(int)(activity.getResources().getDisplayMetrics().heightPixels*.9f));}dialog.show();
    }

    /** Optional card picture from assets/themes/preview, decoded small for weak phones. */
    private static android.graphics.Bitmap preview(Activity a,String id){
        for(String ext:new String[]{".jpg",".png",".webp"}){
            String path="themes/preview/"+id+ext;
            try{
                android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options();
                o.inJustDecodeBounds=true;
                try(java.io.InputStream in=a.getAssets().open(path)){android.graphics.BitmapFactory.decodeStream(in,null,o);}
                o.inSampleSize=1;
                while(o.outWidth/(o.inSampleSize*2)>=600)o.inSampleSize*=2;
                o.inJustDecodeBounds=false;
                try(java.io.InputStream in=a.getAssets().open(path)){return android.graphics.BitmapFactory.decodeStream(in,null,o);}
            }catch(java.io.IOException ignored){
            }
        }
        return null;
    }

    private static void editUrl(Activity a,int index,Runnable done){
        EditText input=new EditText(a);input.setSingleLine(true);input.setText(ThemePackageManager.packageUrl(a,index));input.setHint("https://example.com/theme.zip");input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        new AlertDialog.Builder(a).setTitle("Package URL · "+ThemeManager.NAMES[index]).setMessage("Paste a direct HTTPS link to this character's complete ZIP package.").setView(input)
                .setPositiveButton("SAVE",(d,w)->{String value=input.getText().toString().trim();ThemePackageManager.setPackageUrl(a,index,value);done.run();})
                .setNegativeButton("CANCEL",null).show();
    }
    private static TextView button(Activity a,String text,int accent,boolean filled){TextView t=new TextView(a);t.setText(text);t.setTextColor(Color.WHITE);t.setTextSize(10);t.setTypeface(Typeface.DEFAULT_BOLD);t.setGravity(Gravity.CENTER);t.setPadding(dp(a,8),0,dp(a,8),0);GradientDrawable b=new GradientDrawable();b.setCornerRadius(dp(a,9));b.setColor(filled?ScreenThemeHelper.alpha(accent,205):0x22FFFFFF);b.setStroke(dp(a,1),ScreenThemeHelper.alpha(accent,220));t.setBackground(b);LiquidGlass.attachPressSpring(t);return t;}
}
