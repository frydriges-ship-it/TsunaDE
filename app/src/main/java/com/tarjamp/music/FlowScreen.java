package com.tarjamp.music;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.content.res.ColorStateList;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.Future;

/** Flow's presentation layer. The existing recommendation worker and PlayerService
 * remain the only sources of tracks and playback state. */
final class FlowScreen extends FrameLayout implements FlowArtView.Listener {
    final MainActivity host;final boolean demo;final FlowArtView art;final TextView title,artist,stats;
    final View brand,player,menu,gesture;final TextView heading,description,action,dislike,note;
    final HorizontalScrollView filters;final TextView[] chips=new TextView[5];final Pill[] chipPills=new Pill[5];final Pill actionPill=new Pill(true);
    private final LinkedHashMap<Long,FlowArtView.Item> cache=new LinkedHashMap<>(16,.75f,true);
    private final HashMap<Long,Future<?>> tasks=new HashMap<>();
    private final ArrayList<FlowArtView.Item> window=new ArrayList<>(7);
    private final HashSet<Long> included=new HashSet<>();
    private FlowColors current=FlowColors.DEFAULT;
    int sceneDark(){return current.dark;}
    private long nextPreview;private boolean sceneVisible=true,active,wasPlaying;private int selectedChip=-1;
    private int gestureX,gestureY;private int renderedTitleSize=0;
    FlowScreen(MainActivity h,boolean demo){
        super(h);host=h;this.demo=demo;setClipChildren(true);setBackgroundColor(FlowColors.DEFAULT.dark);
        art=new FlowArtView(h,this);addView(art,new FrameLayout.LayoutParams(-1,-1));
        brand=new TsunamiMark(h);brand.setContentDescription("Логотип ЦУНАМИ");add(brand);
        player=h.glyph("player",Color.WHITE,21,()->{if(!demo)h.go("player");});player.setContentDescription("Открыть плеер");add(player);
        menu=h.glyph("more",Color.WHITE,21,()->{if(!demo)showMenu();});menu.setContentDescription("Настройки потока");add(menu);
        heading=label("Твой поток",28,Color.WHITE);heading.setTypeface(FontCatalog.medium(h.fontStyle));add(heading);
        description=label("Бесконечная лента музыки\nна твоей волне",14,0xffcec4dc);description.setMaxLines(2);add(description);
        filters=new HorizontalScrollView(h);filters.setHorizontalScrollBarEnabled(false);filters.setOverScrollMode(OVER_SCROLL_NEVER);filters.setFillViewport(false);LinearLayout strip=new LinearLayout(h);strip.setGravity(Gravity.CENTER_VERTICAL);strip.setPadding(dp(13),0,dp(13),0);
        String[] names={"✦  Для меня","ϟ  Энергично","☾  Спокойно","☆  Новое","♥  Любимое"};
        for(int i=0;i<chips.length;i++){final int index=i;TextView v=label(names[i],12,Color.WHITE);v.setMaxLines(1);v.setPadding(dp(12),0,dp(12),0);Pill pill=new Pill(false);chipPills[i]=pill;v.setBackground(pill);v.setContentDescription(names[i].substring(3));v.setOnClickListener(o->{if(!demo)chooseMood(index);});LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(38));lp.rightMargin=dp(7);strip.addView(v,lp);chips[i]=v;}
        filters.addView(strip,new FrameLayout.LayoutParams(-2,-1));add(filters);
        artist=label("",Math.max(11,Math.min(21,host.designInt("tsunamiArtistSize",15))),0xffc9bfd7);artist.setVisibility(host.designFlag("tsunamiArtist",true)?VISIBLE:INVISIBLE);artist.setSingleLine(true);artist.setEllipsize(TextUtils.TruncateAt.END);add(artist);
        title=label("Музыка из твоей коллекции",26,Color.WHITE);title.setVisibility(host.designFlag("tsunamiTitle",true)?VISIBLE:INVISIBLE);title.setTypeface(FontCatalog.medium(h.fontStyle));title.setMaxLines(1);title.setEllipsize(TextUtils.TruncateAt.END);add(title);title.setOnClickListener(v->{if(!demo&&host.service!=null&&host.service.current()!=null)host.go("player");});
        note=label("",11,0xffb4a9ca);note.setSingleLine(true);note.setEllipsize(TextUtils.TruncateAt.END);add(note);
        action=label("∞   Запустить поток   ▶",17,Color.WHITE);action.setTypeface(FontCatalog.medium(h.fontStyle));action.setBackground(actionPill);action.setOnClickListener(v->{if(!demo)host.waveAction();});action.setContentDescription("Запустить волну");add(action);
        dislike=label("⊘",23,0xffd5c9e2);dislike.setContentDescription("Не подходит");dislike.setOnClickListener(v->{if(!demo)exclude();});add(dislike);
        stats=label("",12,0xffb4a9ca);stats.setVisibility(GONE);add(stats); // count worker still owns the count
        gesture=new View(h);gesture.setContentDescription("Воспроизвести ЦУНАМИ");gesture.setOnClickListener(v->{if(!demo)activate();});
        gesture.setOnTouchListener((v,e)->demo||art.touch(v,e,e.getX()+gestureX,e.getY()+gestureY));add(gesture);
        syncChips();
        if(demo){
            Track now=h.service==null?null:h.service.current();if(now==null&&!h.tracks.isEmpty())now=h.tracks.get(0);
            if(now==null){FlowArtView.Item item=new FlowArtView.Item(null,-1);install(item,h.glassDemoArtwork());window.add(item);art.bind(window,0);artist.setText("ЦУНАМИ");title.setText("Твой поток");}
            else{FlowArtView.Item middle=item(now,-1);included.add(now.id);ArrayList<FlowArtView.Item> guests=new ArrayList<>(6);for(Track t:h.tracks){if(guests.size()>=6)break;if(included.add(t.id))guests.add(item(t,-1));}int index=Math.min(3,guests.size()/2);window.addAll(guests.subList(0,index));window.add(middle);window.addAll(guests.subList(index,guests.size()));art.bind(window,index);load(middle);for(FlowArtView.Item i:window)load(i);}
            action.setText("∞   Продолжить поток   ▶");
        }
    }
    private int dp(float v){return host.dp(v);}
    private TextView label(String t,int size,int color){TextView v=host.text(t,size,color);v.setGravity(Gravity.CENTER);v.setIncludeFontPadding(false);return v;}
    private void add(View v){addView(v,new FrameLayout.LayoutParams(1,1,Gravity.TOP|Gravity.LEFT));}
    private void place(View v,int x,int y,int w,int h){FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)v.getLayoutParams();lp.leftMargin=x;lp.topMargin=y;lp.width=Math.max(0,w);lp.height=Math.max(0,h);}
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);if(w==0||h==0){super.onMeasure(ws,hs);return;}
        boolean wide=w>h*1.14f||demo&&h<dp(400);boolean compact=h<dp(555);int top=demo?dp(3):host.safeTop+dp(3);int header=compact?dp(33):dp(40);int gutter=dp(14);
        place(brand,gutter,top,dp(148),header);place(menu,w-gutter-dp(40),top,dp(40),header);place(player,w-gutter-dp(80),top,dp(40),header);
        float s,cx,cy,lower,mx,my,mw;int artistY,titleY,actionY,actionH,labelsX,labelsW;
        if(wide){
            int left=Math.round(w*.52f),right=w-left;int base=top+header+dp(5);int labelTop=base+dp(36+34+43);
            place(heading,left,base,right,dp(31));place(description,left,base+dp(32),right,dp(32));place(filters,left,base+dp(67),right,dp(42));
            cx=left*.5f;cy=top+(h-top)*.48f;s=Math.min(left*.47f*host.designInt("tsunamiCoverScale",100)/100f,(h-top-header)*.56f);lower=h*.79f;
            labelsX=left+dp(10);labelsW=right-dp(20);artistY=Math.max(labelTop,top+(h-top)/2);titleY=artistY+dp(22);actionH=dp(46);actionY=h-dp(56);mx=left+right*.5f;my=Math.min(actionY-dp(7),titleY+dp(45));mw=Math.min(dp(132),right*.42f);
            gestureX=0;gestureY=Math.max(top+header,(int)(cy-s*.57));place(gesture,gestureX,gestureY,left,Math.max(1,(int)(s*1.19f)));
        }else{
            int base=top+header+(compact?dp(4):dp(13));int headH=compact?dp(30):dp(37),descH=compact?dp(29):dp(39);int chipTop=base+headH+descH+(compact?dp(4):dp(12));
            place(heading,0,base,w,headH);place(description,dp(16),base+headH,w-dp(32),descH);place(filters,0,chipTop,w,dp(43));
            actionH=compact?dp(46):dp(56);actionY=h-actionH-dp(compact?10:21);int cardTop=chipTop+dp(compact?47:54);
            float maxSize=Math.max(dp(56),actionY-cardTop-dp(compact?106:140));
            s=Math.min(w*.445f*host.designInt("tsunamiCoverScale",100)/100f,maxSize*.89f);s=Math.min(s,dp(265));if(!compact)s=Math.min(s,Math.max(dp(100),h*.29f));cx=w*.5f;cy=cardTop+s*.52f;
            labelsX=dp(33);labelsW=w-dp(66);artistY=(int)(cy+s*.52f)+dp(compact?12:24);titleY=artistY+dp(compact?20:25);my=Math.min(actionY-dp(14),titleY+dp(compact?42:52));mx=cx;mw=w*.31f;lower=Math.min(h*.89f,Math.max(my+dp(22),actionY-dp(compact?13:64)));
            gestureX=0;gestureY=Math.max(chipTop+dp(43),(int)(cy-s*.61f));place(gesture,0,gestureY,w,Math.max(1,(int)(s*1.18f)));
        }
        int titleH=dp(compact?29:37);int aWidth=Math.min(labelsW,dp(310));int aX=labelsX+(labelsW-aWidth)/2;
        place(artist,labelsX,artistY,labelsW,dp(22));place(title,labelsX,titleY,labelsW,titleH);
        place(dislike,labelsX+labelsW-dp(8),titleY,dp(34),dp(34));place(note,labelsX,Math.min(actionY-dp(17),(int)my+dp(15)),labelsW,dp(16));
        place(action,aX,actionY,aWidth,actionH);
        int targetTitle=compact?22:Math.max(20,Math.min(32,host.designInt("tsunamiTitleSize",26)));if(renderedTitleSize!=targetTitle){title.setTextSize(targetTitle);renderedTitleSize=targetTitle;}
        art.geometry(cx,cy,wide?Math.round(w*.52f):w,s,lower,mx,my,mw);super.onMeasure(ws,hs);
    }
    void setSceneVisible(boolean b){sceneVisible=b;art.sceneVisible(b);}
    Bitmap artwork(){return art.artwork();}
    Track visibleTrack(){FlowArtView.Item i=art.visibleItem();return i==null?null:i.track;}
    void step(int direction){if(!host.waveStarting){nextPreview=SystemClock.elapsedRealtime()+interval();art.step(direction);}}
    private long interval(){return Math.max(4,host.designInt("tsunamiIdleSeconds",12))*1000L;}
    void tickPreview(){
        if(demo||!sceneVisible)return;sync();if(active||host.waveStarting||art.busy()||!host.designFlag("tsunamiIdleArt",true)||host.service!=null&&host.service.isPlaying())return;
        if(nextPreview==0)nextPreview=SystemClock.elapsedRealtime()+interval();
        if(SystemClock.elapsedRealtime()>=nextPreview&&window.size()>1)step(1);
    }
    void sync(){
        if(demo)return;active=host.currentWave();PlayerService s=host.service;wasPlaying=s!=null&&(s.isPlaying()||!s.ready&&s.playWhenReady);window.clear();included.clear();int midpoint=0;
        if(active&&s.index>=0&&s.index<s.queue.size()){
            int n=s.queue.size(),at=s.index;ArrayList<Integer> before=new ArrayList<>(3),after=new ArrayList<>(3);
            // The first adjacent slot is the actual manual skip destination, including shuffle.
            if(s.shuffle){int previous=s.peekSwipe(-1),next=s.peekSwipe(1);if(previous>=0&&previous!=at)before.add(previous);if(next>=0&&next!=at)after.add(next);
                for(int slot:s.history)if(before.size()<3&&slot!=at&&!before.contains(slot)&&!after.contains(slot))before.add(slot);
                for(int slot:s.shuffleBag)if(after.size()<3&&slot!=at&&!before.contains(slot)&&!after.contains(slot))after.add(slot);
            }else{
                HashSet<Integer> used=new HashSet<>();used.add(at);
                for(int d=1;d<=3;d++){int f=Math.floorMod(at+d,n),b=Math.floorMod(at-d,n);if(used.add(f))after.add(f);if(used.add(b))before.add(b);}
            }
            FlowArtView.Item middle=item(s.current(),at);included.add(middle.id);
            for(int j=before.size()-1;j>=0;j--){int slot=before.get(j);if(slot>=0&&slot<n)addUnique(item(s.queue.get(slot),slot));}midpoint=window.size();window.add(middle);
            for(int slot:after)if(slot>=0&&slot<n)addUnique(item(s.queue.get(slot),slot));
        }else if(host.tsunamiPreviewSignature.equals(host.waveSignature())){
            TsunamiPreviewCycle<Track> cycle=host.tsunamiPreviews;Track ordinary=s==null?null:s.current();
            if(ordinary!=null&&wasPlaying&&cycle.contains(ordinary)&&host.tsunamiFollowedId!=ordinary.id){host.tsunamiFollowedId=ordinary.id;cycle.select(ordinary);}
            if(cycle.peek(0)==null&&cycle.size()>0)cycle.step(1);
            Track c=cycle.peek(0);
            if(c!=null){FlowArtView.Item middle=item(c,-1);included.add(c.id);ArrayList<FlowArtView.Item> before=new ArrayList<>(3),after=new ArrayList<>(3);
                for(int j=1;j<=3;j++){Track a=cycle.peek(j),b=cycle.peek(-j);if(a!=null&&included.add(a.id))after.add(item(a,-1));if(b!=null&&included.add(b.id))before.add(item(b,-1));}
                for(int i=before.size()-1;i>=0;i--)window.add(before.get(i));midpoint=window.size();window.add(middle);window.addAll(after);
                host.tsunamiPreviewTrack=c;
            }
        }
        // Do not rebind while dragging when the recommendation list is unchanged.
        art.bind(window,midpoint);focus(art.visibleItem());
        if(!window.isEmpty())load(window.get(midpoint));for(FlowArtView.Item i:window)load(i);evict();
        syncChips();String label=host.waveStarting?"Подбираем музыку…":active?(wasPlaying?"Приостановить поток":"Продолжить поток"):"Запустить поток";
        String display="∞   "+label+(active&&wasPlaying?"   Ⅱ":"   ▶");if(!TextUtils.equals(action.getText(),display))action.setText(display);
        action.setEnabled(!host.waveStarting&&!window.isEmpty());action.setAlpha(action.isEnabled()?1:.6f);
        action.setContentDescription(active?(wasPlaying?"Пауза":"Продолжить поток"):"Запустить волну");
        gesture.setContentDescription(active?"Открыть плеер":"Воспроизвести ЦУНАМИ");dislike.setVisibility(window.isEmpty()?INVISIBLE:VISIBLE);
        note.setText("");note.setVisibility(INVISIBLE);
    }
    private void addUnique(FlowArtView.Item i){if(included.add(i.id))window.add(i);}
    private FlowArtView.Item item(Track t,int slot){
        FlowArtView.Item v=cache.get(t.id);if(v==null){v=new FlowArtView.Item(t,slot);cache.put(t.id,v);Bitmap b=host.cachedArtwork(t);if(b!=null)install(v,b);}v.slot=slot;return v;
    }
    private static Bitmap scaled(Bitmap b,int max){
        if(b==null||b.isRecycled())return null;if(Math.max(b.getWidth(),b.getHeight())>max){float f=max/(float)Math.max(b.getWidth(),b.getHeight());b=Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*f)),Math.max(1,Math.round(b.getHeight()*f)),true);}return b.getConfig()==Bitmap.Config.HARDWARE?b.copy(Bitmap.Config.ARGB_8888,false):b;
    }
    private void install(FlowArtView.Item item,Bitmap b){
        Bitmap bounded=scaled(b,720);if(bounded==null)return;item.previous=item.image;item.oldColors=item.at(SystemClock.uptimeMillis(),false);item.imageAt=SystemClock.uptimeMillis();item.image=bounded;item.soft=Bitmap.createScaledBitmap(bounded,96,96,true);item.colors=FlowColors.from(host.paletteFor(bounded));art.artworkChanged();
    }
    private final HashSet<Long> finished=new HashSet<>();
    private void load(FlowArtView.Item item){
        if(item.track==null||tasks.containsKey(item.id)||finished.contains(item.id)||item.image!=null&&item.image.getWidth()>=500&&item.image.getHeight()>=500)return;Track t=item.track;
        tasks.put(item.id,host.coverWorker.submit(()->{Bitmap b=null;try{b=host.customBitmap(AlbumArtKey.key(t));if(b==null)b=host.decodeArtwork(t);b=scaled(b,720);}catch(Exception ignored){}final Bitmap result=b;host.runOnUiThread(()->{
            tasks.remove(item.id);if(host.destroyed||cache.get(item.id)!=item)return;finished.add(item.id);if(result!=null)install(item,result);
        });}));
    }
    private void evict(){
        Iterator<Map.Entry<Long,FlowArtView.Item>> it=cache.entrySet().iterator();while(cache.size()>12&&it.hasNext()){Map.Entry<Long,FlowArtView.Item> e=it.next();if(included.contains(e.getKey()))continue;Future<?> f=tasks.remove(e.getKey());if(f!=null)f.cancel(true);finished.remove(e.getKey());it.remove();}
    }
    @Override public void focus(FlowArtView.Item item){
        Track t=item==null?null:item.track;String name=t==null?"Нет подходящих треков":t.title;String who=t==null?"Измени настройки потока":t.artist;
        if(t==null&&!host.tsunamiPreviewSignature.equals(host.waveSignature())){name="Музыка из твоей коллекции";who="Подбираем треки";}
        if(!TextUtils.equals(title.getText(),name)){title.setText(name);title.setContentDescription(t==null?name:(active?name:"Предпросмотр: "+name));}
        String spoken=t==null?name:(active?name:"Предпросмотр: "+name);if(!TextUtils.equals(title.getContentDescription(),spoken))title.setContentDescription(spoken);if(!TextUtils.equals(artist.getText(),who))artist.setText(who);
    }
    @Override public void choose(FlowArtView.Item item){
        if(demo||item==null||item.track==null)return;nextPreview=SystemClock.elapsedRealtime()+interval();host.haptic(gesture,"track");
        if(host.currentWave()){PlayerService s=host.service;if(item.slot>=0&&item.slot<s.queue.size()&&s.queue.get(item.slot).id==item.id){int next=s.peekSwipe(1),previous=s.peekSwipe(-1);boolean done=next==item.slot?s.swipeTo(item.id,1):previous==item.slot&&s.swipeTo(item.id,-1);if(!done)s.selectQueueEntry(item.slot);}}
        else if(host.tsunamiPreviews.contains(item.track)){host.tsunamiPreviews.select(item.track);host.tsunamiPreviewTrack=item.track;}
        sync();
    }
    @Override public void activate(){if(!demo){if(host.currentWave())host.go("player");else host.waveAction();}}
    void syncChips(){
        int which=host.mixMode.equals("Не прослушано")?3:host.mixMode.equals("Избранное")?4:host.waveMood.equals("Энергичная")?1:host.waveMood.equals("Спокойная")?2:0;
        if(which==selectedChip)return;selectedChip=which;for(int i=0;i<chips.length;i++){chipPills[i].active=i==which;chipPills[i].invalidateSelf();chips[i].setSelected(i==which);}
    }
    private void chooseMood(int i){if(i==selectedChip&&i!=0)return;host.mixMode=i==3?"Не прослушано":i==4?"Избранное":"Вся коллекция";host.waveMood=i==1?"Энергичная":i==2?"Спокойная":"";host.waveTempo="";host.changeWave(0,host.mixMode);nextPreview=SystemClock.elapsedRealtime()+interval();}
    private void exclude(){
        Track t=visibleTrack();if(t==null)return;host.actionSheet("Не подходит?",t.title,new String[]{"Не рекомендовать этот трек","Отмена"},null,i->{if(i!=0)return;host.getSharedPreferences("mix-excluded",0).edit().putBoolean(host.mixKey(t),true).apply();
            if(host.currentWave()&&host.service.current()!=null&&host.service.current().id==t.id){host.activeWaveRevision=host.service.queueRevision+1;host.service.removeAt(host.service.index);}
            else host.tsunamiPreviews.remove(t);
            host.updateMixStats();sync();});
    }
    private void showMenu(){host.actionSheet("Tsuna Flow","",new String[]{"Настроить поток","Оформление ЦУНАМИ","Настройки ЦУНАМИ","Остановить поток"},new String[]{"mix","editor","more","stop"},i->{if(i==0)host.tsunamiAllFilters();else if(i==1)host.openEditorTab(8);else if(i==2)host.mixSettings();else host.stopTsunami();});}
    @Override public void colors(FlowColors c){
        if(current.cool==c.cool&&current.warm==c.warm)return;current=c;if(!demo&&host.mixDeck!=null&&host.mixDeck.hero.flow==this&&host.mixDeck.first!=null){host.mixDeck.first.setBackgroundColor(c.dark);host.mixDeck.library.setBackgroundColor(c.dark);host.mixDeck.column.setBackgroundColor(c.dark);if(host.stage!=null&&host.page.equals("mix"))host.stage.setBackgroundColor(c.dark);}actionPill.colors=c;actionPill.invalidateSelf();
        if(selectedChip>=0){Pill pill=chipPills[selectedChip];pill.colors=c;pill.invalidateSelf();}
    }
    @Override protected void onDetachedFromWindow(){for(Future<?> f:tasks.values())f.cancel(true);tasks.clear();super.onDetachedFromWindow();}
    static final class Pill extends Drawable{
        final Paint paint=new Paint(3);final RectF rect=new RectF();final boolean main;FlowColors colors=FlowColors.DEFAULT;boolean active;private int cool,warm;private LinearGradient gradient;
        Pill(boolean primary){main=primary;active=primary;}
        @Override public void draw(Canvas c){Rect bounds=getBounds();float pad=main?3:2;rect.set(bounds.left+pad,bounds.top+pad,bounds.right-pad,bounds.bottom-pad);float r=rect.height()/2;
            paint.setShader(null);paint.setStyle(Paint.Style.FILL);paint.setColor(active?0xc522142c:0x282f2944);c.drawRoundRect(rect,r,r,paint);
            if(active){if(gradient==null||cool!=colors.cool||warm!=colors.warm){cool=colors.cool;warm=colors.warm;gradient=new LinearGradient(rect.left,0,rect.right,0,warm,cool,Shader.TileMode.CLAMP);}paint.setShader(gradient);paint.setStyle(Paint.Style.STROKE);for(int i=4;i>=1;i--){paint.setStrokeWidth(i==1?1.7f:i*2.7f);paint.setAlpha(i==1?255:12+i*3);c.drawRoundRect(rect,r,r,paint);}paint.setShader(null);paint.setStyle(Paint.Style.FILL);paint.setAlpha(255);}
        }
        @Override public void onBoundsChange(Rect b){gradient=null;}
        @Override public void setAlpha(int a){paint.setAlpha(a);}
        @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
