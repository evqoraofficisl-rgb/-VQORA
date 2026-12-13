package com.ludokingdom.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import java.util.Random;

public class LudoView extends View {
    private final Paint p = new Paint(3);
    private final Random random = new Random();
    private final int[] colors = { Color.rgb(226,55,66), Color.rgb(35,145,83), Color.rgb(244,190,43), Color.rgb(48,112,220) };
    private final String[] names = {"RED", "GREEN", "YELLOW", "BLUE"};
    private final int[][] track = {
        {6,1},{6,2},{6,3},{6,4},{6,5},{5,6},{4,6},{3,6},{2,6},{1,6},{0,6},{0,7},{0,8},
        {1,8},{2,8},{3,8},{4,8},{5,8},{6,9},{6,10},{6,11},{6,12},{6,13},{6,14},
        {7,14},{8,14},{8,13},{8,12},{8,11},{8,10},{8,9},{9,8},{10,8},{11,8},{12,8},{13,8},
        {14,8},{14,7},{14,6},{13,6},{12,6},{11,6},{10,6},{9,6},{8,5},{8,4},{8,3},{8,2},
        {8,1},{8,0},{7,0},{6,0}
    };
    private final int[] starts = {0,13,26,39};
    private final int[][][] bases = {
        {{1,1},{1,4},{4,1},{4,4}},
        {{1,10},{1,13},{4,10},{4,13}},
        {{10,10},{10,13},{13,10},{13,13}},
        {{10,1},{10,4},{13,1},{13,4}}
    };
    private final int[][][] lanes = {
        {{1,7},{2,7},{3,7},{4,7},{5,7}},
        {{7,13},{7,12},{7,11},{7,10},{7,9}},
        {{13,7},{12,7},{11,7},{10,7},{9,7}},
        {{7,1},{7,2},{7,3},{7,4},{7,5}}
    };
    private final int[][] steps = new int[4][4];
    private int turn = 0, dice = 0;
    private boolean rolled = false, gameOver = false;
    private String message = "RED: tap ROLL to begin";
    private float boardX, boardY, boardSize, cell, rollTop, rollBottom;
    private float[][] tokenX = new float[4][4], tokenY = new float[4][4];
    private float rollLeft, rollRight;
    private final int bg = Color.rgb(16,22,35);

    public LudoView(Context c) {
        super(c);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        for (int a=0;a<4;a++) for(int b=0;b<4;b++) steps[a][b] = -1;
    }

    private void paint(int color) { p.setColor(color); p.setStyle(Paint.Style.FILL); p.setStrokeWidth(1); }
    private void round(Canvas c,float l,float t,float r,float b,float rad,int color) {
        paint(color); c.drawRoundRect(new RectF(l,t,r,b),rad,rad,p);
    }
    private void circle(Canvas c,float x,float y,float r,int color) { paint(color); c.drawCircle(x,y,r,p); }
    private float cx(int col) { return boardX+(col+.5f)*cell; }
    private float cy(int row) { return boardY+(row+.5f)*cell; }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        c.drawColor(bg);
        float w=getWidth(), h=getHeight();
        p.setTypeface(android.graphics.Typeface.create("sans-serif",1));
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(Math.min(w*.065f,30));
        paint(Color.WHITE); c.drawText("LUDO KINGDOM",w/2f, h*.055f,p);
        p.setTextSize(Math.min(w*.027f,13)); paint(Color.rgb(164,178,202));
        c.drawText("LOCAL PASS & PLAY  •  2–4 PLAYERS",w/2f,h*.085f,p);

        boardSize=Math.min(w-24,h*.64f);
        cell=boardSize/15f; boardX=(w-boardSize)/2f; boardY=h*.13f;
        round(c,boardX-4,boardY-4,boardX+boardSize+4,boardY+boardSize+4,18,Color.rgb(240,243,249));
        drawBoard(c);
        drawTokens(c);

        float panelY=boardY+boardSize+18;
        round(c,18,panelY,w-18,h-18,22,Color.rgb(28,37,55));
        p.setTextAlign(Paint.Align.LEFT); p.setTextSize(15); paint(Color.WHITE);
        c.drawText(gameOver ? names[turn]+" WINS!" : names[turn]+" PLAYER TURN",34,panelY+28,p);
        p.setTextSize(12); paint(Color.rgb(176,190,212));
        c.drawText(message,34,panelY+50,p);

        float btnW=Math.min(130,w*.34f), btnH=54;
        rollLeft=w-btnW-30; rollRight=w-20; rollTop=panelY+62; rollBottom=rollTop+btnH;
        round(c,rollLeft,rollTop,rollRight,rollBottom,16, rolled?Color.rgb(91,105,127):Color.rgb(245,190,54));
        p.setTextAlign(Paint.Align.CENTER); p.setTextSize(16); paint(rolled?Color.WHITE:Color.rgb(30,35,45));
        c.drawText(gameOver?"NEW GAME":rolled?"CHOOSE TOKEN":"ROLL  🎲",(rollLeft+rollRight)/2f,rollTop+34,p);
        p.setTextSize(10); paint(Color.rgb(164,178,202));
        c.drawText("Six to leave home • Reach the center to win",w/2f,h-8,p);
    }

    private void drawBoard(Canvas c) {
        round(c,boardX,boardY,boardX+boardSize,boardY+boardSize,10,Color.WHITE);
        // Four colored home quarters
        int[][] origin={{0,0},{0,9},{9,9},{9,0}};
        int[] playerFor={{0},{1},{2},{3}};
        for(int q=0;q<4;q++) {
            int pl=playerFor[q][0], x=origin[q][0], y=origin[q][1];
            round(c,boardX+x*cell+2,boardY+y*cell+2,boardX+(x+6)*cell-2,boardY+(y+6)*cell-2,9,colors[pl]);
            round(c,boardX+(x+1)*cell,boardY+(y+1)*cell,boardX+(x+5)*cell,boardY+(y+5)*cell,7,Color.WHITE);
            for(int k=0;k<4;k++) {
                float tx=cx(bases[pl][k][1]), ty=cy(bases[pl][k][0]);
                circle(c,tx,ty,cell*.39f,Color.rgb(226,230,238));
                circle(c,tx,ty,cell*.29f,Color.WHITE);
            }
        }
        // Outer race track
        for(int i=0;i<track.length;i++) {
            int row=track[i][0], col=track[i][1];
            int colr=Color.rgb(245,247,251);
            if(i%13==0) colr=colors[i/13];
            round(c,boardX+col*cell+1,boardY+row*cell+1,boardX+(col+1)*cell-1,boardY+(row+1)*cell-1,3,colr);
        }
        // Safe spaces
        int[] safe={0,8,13,21,26,34,39,47};
        for(int idx:safe) {
            int r=track[idx][0],co=track[idx][1];
            circle(c,cx(co),cy(r),cell*.14f,Color.rgb(110,123,145));
        }
        // Home lanes
        for(int pl=0;pl<4;pl++) for(int k=0;k<5;k++) {
            int r=lanes[pl][k][0], co=lanes[pl][k][1];
            round(c,boardX+co*cell+1,boardY+r*cell+1,boardX+(co+1)*cell-1,boardY+(r+1)*cell-1,3,colors[pl]);
        }
        // Center finish diamond
        float x=cx(7), y=cy(7), half=cell*1.48f;
        Path d=new Path(); d.moveTo(x,y-half); d.lineTo(x+half,y); d.lineTo(x,y+half); d.lineTo(x-half,y); d.close();
        paint(Color.WHITE); c.drawPath(d,p);
        Path a=new Path(); a.moveTo(x,y-half); a.lineTo(x-half,y); a.lineTo(x,y); a.close(); paint(colors[0]); c.drawPath(a,p);
        Path b=new Path(); b.moveTo(x,y-half); b.lineTo(x+half,y); b.lineTo(x,y); b.close(); paint(colors[3]); c.drawPath(b,p);
        Path cc=new Path(); cc.moveTo(x-half,y); cc.lineTo(x,y+half); cc.lineTo(x,y); cc.close(); paint(colors[1]); c.drawPath(cc,p);
        Path e=new Path(); e.moveTo(x+half,y); e.lineTo(x,y+half); e.lineTo(x,y); e.close(); paint(colors[2]); c.drawPath(e,p);
    }

    private float[] position(int pl,int token) {
        int s=steps[pl][token];
        if(s<0) {
            int[][] b=bases[pl];
            return new float[]{cx(b[token][1]),cy(b[token][0])};
        }
        if(s>=56) return new float[]{cx(7)+(token%2-.5f)*cell*.32f,cy(7)+(token/2-.5f)*cell*.32f};
        if(s>=51) {
            int[] pos=lanes[pl][s-51];
            return new float[]{cx(pos[1]),cy(pos[0])};
        }
        int idx=(starts[pl]+s)%52;
        return new float[]{cx(track[idx][1]),cy(track[idx][0])};
    }

    private void drawTokens(Canvas c) {
        for(int pl=0;pl<4;pl++) for(int t=0;t<4;t++) {
            float[] pos=position(pl,t); tokenX[pl][t]=pos[0]; tokenY[pl][t]=pos[1];
            float rad=cell*.30f;
            circle(c,pos[0]+2,pos[1]+3,rad,Color.argb(90,0,0,0));
            circle(c,pos[0],pos[1],rad,colors[pl]);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(Color.WHITE); c.drawCircle(pos[0],pos[1],rad,p);
            p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(cell*.26f); paint(Color.WHITE);
            c.drawText(""+(t+1),pos[0],pos[1]+cell*.09f,p);
        }
    }

    private void rollDice() {
        dice=random.nextInt(6)+1; rolled=true;
        boolean any=false;
        for(int t=0;t<4;t++) if(canMove(turn,t)) any=true;
        message="You rolled "+dice+". Tap a glowing token.";
        if(!any) {
            message="No valid move. Next player's turn.";
            rolled=false; if(dice!=6) turn=(turn+1)%4;
        }
        invalidate();
    }
    private boolean canMove(int pl,int t) {
        int s=steps[pl][t];
        if(s<0) return dice==6;
        return s<56 && s+dice<=56;
    }
    private void moveToken(int t) {
        if(!canMove(turn,t)) { message="That token cannot move. Choose another."; invalidate(); return; }
        if(steps[turn][t]<0) steps[turn][t]=0; else steps[turn][t]+=dice;
        int moved=steps[turn][t];
        if(moved<51) {
            int landed=(starts[turn]+moved)%52;
            int[] safe={0,8,13,21,26,34,39,47}; boolean isSafe=false;
            for(int v:safe) if(v==landed) isSafe=true;
            if(!isSafe) for(int pl=0;pl<4;pl++) if(pl!=turn) for(int ot=0;ot<4;ot++) {
                if(steps[pl][ot]>=0 && steps[pl][ot]<51 && (starts[pl]+steps[pl][ot])%52==landed) {
                    steps[pl][ot]=-1; message=names[pl]+" token captured!";
                }
            }
        }
        int finished=0; for(int v:steps[turn]) if(v>=56) finished++;
        if(finished==4) { gameOver=true; message=names[turn]+" wins the game!"; }
        else if(dice==6) message="Great! You rolled six. Roll again.";
        else { turn=(turn+1)%4; message="Next: "+names[turn]+". Tap ROLL."; }
        rolled=false; invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if(e.getAction()!=MotionEvent.ACTION_UP) return true;
        float x=e.getX(), y=e.getY();
        if(gameOver) { if(y>=rollTop && x>=rollLeft) resetGame(); return true; }
        if(y>=rollTop && y<=rollBottom && x>=rollLeft) {
            if(!rolled) rollDice();
            invalidate(); return true;
        }
        if(rolled) {
            for(int t=0;t<4;t++) {
                float dx=x-tokenX[turn][t], dy=y-tokenY[turn][t];
                if(dx*dx+dy*dy<cell*cell*.55f) { moveToken(t); return true; }
            }
            message="Tap one of your tokens."; invalidate();
        }
        return true;
    }
    private void resetGame() {
        for(int a=0;a<4;a++) for(int b=0;b<4;b++) steps[a][b]=-1;
        turn=0; dice=0; rolled=false; gameOver=false; message="RED: tap ROLL to begin"; invalidate();
    }
}