package com.nexora.drive;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Color;
import android.view.MotionEvent;
import android.view.View;
import android.os.SystemClock;
import java.util.Random;

public class GameView extends View {
  private final Paint p = new Paint(3);
  private final Random random = new Random();
  private float lane = 0, speed = 0.42f, obstacleY = -0.2f, obstacleLane = 0.5f;
  private long last = SystemClock.uptimeMillis();
  private int score = 0, best = 0;
  private boolean crashed = false, started = false;
  private float downX;
  public GameView(Context c) { super(c); setLayerType(View.LAYER_TYPE_SOFTWARE, null); }
  private void fill(Canvas c, int color, float l,float t,float r,float b) { p.setColor(color); p.setStyle(Paint.Style.FILL); c.drawRect(l,t,r,b,p); }
  private void poly(Canvas c,int color,float...xy){Path path=new Path();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);path.close();p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawPath(path,p);}
  private void text(Canvas c,String s,float x,float y,float size,int color){p.setColor(color);p.setTextSize(size);p.setTypeface(android.graphics.Typeface.create("sans-serif-condensed",1));c.drawText(s,x,y,p);}
  @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight();if(w==0||h==0)return;
    long now=SystemClock.uptimeMillis();float dt=Math.min(0.05f,(now-last)/1000f);last=now;
    fill(c,Color.rgb(10,25,39),0,0,w,h);fill(c,Color.rgb(25,75,72),0,h*.42f,w,h);
    // distant skyline
    for(int i=0;i<12;i++){float x=i*w/12f;float bh=(.08f+(i*37%9)*.018f)*h;fill(c,Color.rgb(22,42,53),x,h*.42f-bh,x+w/15,h*.42f);}
    poly(c,Color.rgb(48,51,58),w*.38f,h*.34f,w*.62f,h*.34f,w*.94f,h,w*.06f,h);
    poly(c,Color.rgb(231,191,76),w*.375f,h*.34f,w*.385f,h*.34f,w*.075f,h,w*.06f,h);
    poly(c,Color.rgb(231,191,76),w*.615f,h*.34f,w*.625f,h*.34f,w*.94f,h,w*.925f,h);
    for(int i=0;i<7;i++){float z=((i/7f+ (started&&!crashed?((now/12)%1000)/1000f:0))%1f);float yy=h*(.35f+z*.65f);float xx=w*(.5f-(.5f-lane*.28f)*z);float ww=w*(.003f+z*.012f);fill(c,Color.rgb(240,240,220),xx-ww,yy,xx+ww,yy+h*(.012f+z*.035f));}
    if(started&&!crashed){obstacleY+=dt*speed; if(obstacleY>1.1f){obstacleY=-.15f;obstacleLane=random.nextInt(3)-1;score+=10;speed=Math.min(.85f,speed+.006f);best=Math.max(best,score);} }
    if(obstacleY>0&&obstacleY<1.05f){float z=obstacleY;float x=w*(.5f+obstacleLane*.25f*z);float y=h*(.38f+z*.62f);float cw=w*(.035f+z*.035f),ch=h*(.055f+z*.06f);fill(c,Color.rgb(5,8,12),x-cw*1.2f,y-ch*.12f,x+cw*1.2f,y+ch);fill(c,Color.rgb(220,72,50),x-cw,y-ch,x+cw,y+ch*.7f);fill(c,Color.rgb(35,48,63),x-cw*.72f,y-ch*.75f,x+cw*.72f,y-ch*.12f);fill(c,Color.WHITE,x-cw*.8f,y+ch*.45f,x-cw*.45f,y+ch*.62f);fill(c,Color.WHITE,x+cw*.45f,y+ch*.45f,x+cw*.8f,y+ch*.62f);if(z>.82f&&Math.abs(lane-obstacleLane)<.42f){crashed=true;best=Math.max(best,score);}}
    float cx=w*(.5f+lane*.25f),cy=h*.83f,cw=w*.055f,ch=h*.16f;
    fill(c,Color.rgb(3,6,10),cx-cw*1.05f,cy-ch*.08f,cx+cw*1.05f,cy+ch*.15f);poly(c,Color.rgb(20,120,185),cx-cw,cy+ch*.7f,cx-cw*.78f,cy-ch*.55f,cx-cw*.48f,cy-ch,cx+cw*.48f,cy-ch,cx+cw*.78f,cy-ch*.55f,cx+cw,cy+ch*.7f);poly(c,Color.rgb(150,220,239),cx-cw*.53f,cy-ch*.65f,cx-cw*.35f,cy-ch*.9f,cx+cw*.35f,cy-ch*.9f,cx+cw*.53f,cy-ch*.65f);fill(c,Color.rgb(250,250,240),cx-cw*.82f,cy+ch*.38f,cx-cw*.58f,cy+ch*.52f);fill(c,Color.rgb(250,250,240),cx+cw*.58f,cy+ch*.38f,cx+cw*.82f,cy+ch*.52f);
    text(c,"NEXORA DRIVE",w*.035f,h*.09f,h*.065f,Color.WHITE);text(c,"SCORE  "+score,w*.78f,h*.09f,h*.055f,Color.rgb(255,218,100));
    if(!started||crashed){fill(c,0x99000000,w*.22f,h*.2f,w*.78f,h*.8f);text(c,crashed?"RACE OVER":"READY TO DRIVE",w*.32f,h*.42f,h*.075f,Color.WHITE);text(c,crashed?"TAP TO RESTART":"TAP LEFT / RIGHT TO STEER",w*.32f,h*.56f,h*.045f,Color.rgb(255,218,100));text(c,"BEST  "+best,w*.43f,h*.68f,h*.04f,Color.WHITE);}else{text(c,"◀",w*.08f,h*.94f,h*.08f,0x99ffffff);text(c,"▶",w*.86f,h*.94f,h*.08f,0x99ffffff);}
    postInvalidateDelayed(16);
  }
  @Override public boolean onTouchEvent(MotionEvent e){if(e.getAction()==MotionEvent.ACTION_DOWN){downX=e.getX();return true;}if(e.getAction()==MotionEvent.ACTION_UP){float x=e.getX();if(!started||crashed){started=true;crashed=false;score=0;speed=.42f;obstacleY=-.2f;lane=0;}else if(x<getWidth()*.5f)lane=Math.max(-1, lane-1);else lane=Math.min(1,lane+1);invalidate();return true;}return true;}
}
