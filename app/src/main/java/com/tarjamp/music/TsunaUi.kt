@file:Suppress("EXPOSED_PARAMETER_TYPE", "EXPOSED_PROPERTY_TYPE", "EXPOSED_RETURN_TYPE")
package com.tarjamp.music

import android.graphics.Color as AndroidColor
import androidx.activity.ComponentDialog
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/** Shared Compose chrome. Native playback/scrubbing and recycled media content remain live. */
object TsunaUi {
    class Action(val icon:String, val title:String, val detail:String, val color:Int, val action:Runnable)

    @Composable private fun Theme(h:MainActivity, content:@Composable ()->Unit) {
        val light=ArtworkPalette.relative(h.bg)>.32
        val colors=if(light) lightColorScheme(primary=Color(h.accent),surface=Color(h.bg),onSurface=Color(h.fg))
            else darkColorScheme(primary=Color(h.accent),surface=Color(h.bg),onSurface=Color(h.fg))
        MaterialTheme(colorScheme=colors,content=content)
    }
    private fun font(h:MainActivity, weight:Int)=FontFamily(FontCatalog.face(h.fontStyle,weight,false))

    @Composable private fun Icon(h:MainActivity,id:String,color:Int,modifier:Modifier) {
        val drawable=remember(id,color,h.fontStyle,h.designInt("iconPack",0)){PlayerIcon(id,color,h.dp(26f))}
        Canvas(modifier) {
            drawable.setBounds(0,0,size.width.toInt(),size.height.toInt())
            drawable.draw(drawContext.canvas.nativeCanvas)
        }
    }

    @Composable private fun Touch(h:MainActivity, modifier:Modifier, title:String?, action:Runnable, content:@Composable BoxScope.()->Unit) {
        val interaction=remember{MutableInteractionSource()}
        val pressed by interaction.collectIsPressedAsState()
        val scale by animateFloatAsState(if(pressed&&h.motionFor("touchMotion")) .96f else 1f,
            animationSpec=if(h.motionFor("touchMotion"))spring(dampingRatio=.78f,stiffness=450f) else snap(),label="press")
        Box(modifier
            .then(if(title!=null)Modifier.semantics{contentDescription=title} else Modifier)
            .clickable(interactionSource=interaction,indication=null,role=Role.Button){action.run()}
            .graphicsLayer { scaleX=scale;scaleY=scale }
            .clip(RoundedCornerShape(14.dp))
            .background(if(pressed)Color(h.fg).copy(alpha=.065f) else Color.Transparent),
            contentAlignment=Alignment.Center,content=content)
    }

    @Composable private fun ActionRow(h:MainActivity,item:Action,detail:Boolean=true,chevron:Boolean=false,group:Boolean=true){
        Touch(h,Modifier.fillMaxWidth().heightIn(min=if(group)56.dp else 48.dp),null,item.action) {
            Row(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
                if(item.icon.isNotEmpty()){
                    Icon(h,item.icon,item.color,Modifier.size(24.dp))
                    Spacer(Modifier.width(15.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(item.title,color=Color(item.color),fontFamily=font(h,500),fontSize=15.sp,lineHeight=21.sp)
                    if(detail&&item.detail.isNotBlank()){
                        Spacer(Modifier.height(3.dp))
                        Text(item.detail,color=Color(h.muted),fontFamily=font(h,400),fontSize=12.sp,lineHeight=17.sp)
                    }
                }
                if(chevron)Icon(h,"forward",h.muted,Modifier.size(18.dp))
            }
        }
    }

    @JvmStatic fun navigation(h:MainActivity):ComposeView {
        val labels=listOf("Медиатека","Рекомендации","ЦУНАМИ","Поиск","Настройки")
        val keys=listOf("home","discover","mix","search","menu")
        val icons=listOf("folder","music","mix","search","editor")
        val route=h.page
        val iconOnly=h.navIconsOnly
        return ComposeView(h).apply {
            setContent { Theme(h) {
                Row(Modifier.fillMaxSize().padding(horizontal=2.dp),verticalAlignment=Alignment.CenterVertically){
                    keys.forEachIndexed { index,key ->
                        val active=route==key||(key=="home"&&(route=="library"||route=="stats"))
                        val color=if(active)h.accent else h.muted
                        Touch(h,Modifier.weight(1f).fillMaxHeight().padding(horizontal=2.dp),labels[index],Runnable{h.navAction(key)}){
                            Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                                if(key=="mix"){
                                    AndroidView(factory={ctx->TsunamiMark(ctx,true,color).apply{importantForAccessibility=android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO}},
                                        modifier=Modifier.width((h.skin.navIcon+19).dp).height((h.skin.navIcon+10).dp))
                                }else{
                                    Icon(h,icons[index],color,Modifier.size(h.skin.navIcon.dp))
                                }
                                if(!iconOnly&&key!="mix")Text(labels[index],color=Color(color),fontSize=10.sp,fontFamily=font(h,400),maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }}
        }
    }

    @JvmStatic fun settings(h:MainActivity,rows:List<EngineUi.Entry>,group:Boolean):ComposeView=ComposeView(h).apply{
        setContent { Theme(h) {
            Column(Modifier.fillMaxWidth().padding(horizontal=3.dp,vertical=4.dp)){
                rows.forEachIndexed { i,row ->
                    ActionRow(h,Action(if(group)row.icon else "",row.title,row.detail,h.fg,row.action),chevron=true,group=group)
                    if(i!=rows.lastIndex)Box(Modifier.fillMaxWidth().padding(start=if(group)49.dp else 10.dp,end=10.dp).height(.5.dp).background(Color(h.fg).copy(alpha=.10f)))
                }
            }
        }}
    }

    @Composable private fun Header(h:MainActivity,heading:String,subtitle:String){
        Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){Box(Modifier.width(34.dp).height(4.dp).clip(RoundedCornerShape(4.dp)).background(Color(h.muted).copy(alpha=.48f)))}
        if(heading.isNotBlank()){
            Spacer(Modifier.height(12.dp))
            Text(heading,fontSize=22.sp,lineHeight=28.sp,fontFamily=font(h,500),color=Color(h.fg),maxLines=2,overflow=TextOverflow.Ellipsis)
            if(subtitle.isNotBlank())Text(subtitle,fontSize=13.sp,lineHeight=19.sp,color=Color(h.muted),fontFamily=font(h,400),maxLines=2,overflow=TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(8.dp))
    }

    /** Menus use one scroll container, including in landscape and at large font scales. */
    @JvmStatic fun menu(h:MainActivity,dialog:ComponentDialog,heading:String,subtitle:String,actions:List<Action>,recent:List<Action>):ComposeView=ComposeView(h).apply{
        setViewTreeLifecycleOwner(dialog)
        setViewTreeSavedStateRegistryOwner(dialog)
        setViewTreeViewModelStoreOwner(h)
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent { Theme(h) {
            val maxHeight=(h.resources.configuration.screenHeightDp*.78f).dp
            Column(Modifier.fillMaxWidth().heightIn(max=maxHeight).verticalScroll(rememberScrollState()).padding(horizontal=3.dp,vertical=4.dp)){
                Header(h,heading,subtitle)
                actions.forEachIndexed { i,a ->
                    ActionRow(h,a,chevron=false)
                    if(i==0&&recent.isNotEmpty()){
                        Spacer(Modifier.height(8.dp))
                        Text("Недавние настройки",color=Color(h.muted),fontSize=12.sp,fontFamily=font(h,500),modifier=Modifier.padding(horizontal=10.dp))
                        Spacer(Modifier.height(5.dp))
                        recent.take(6).chunked(3).forEach { chunk ->
                            Row(Modifier.fillMaxWidth().padding(vertical=3.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                chunk.forEach { chip ->
                                    Touch(h,Modifier.weight(1f).heightIn(min=38.dp).clip(RoundedCornerShape(20.dp)).background(Color(h.fg).copy(alpha=.075f)),null,chip.action){
                                        Text(chip.title,color=Color(h.fg),fontFamily=font(h,500),fontSize=11.sp,lineHeight=14.sp,maxLines=2,textAlign=TextAlign.Center,modifier=Modifier.padding(horizontal=5.dp,vertical=7.dp))
                                    }
                                }
                                repeat(3-chunk.size){Spacer(Modifier.weight(1f))}
                            }
                        }
                        Spacer(Modifier.height(9.dp))
                    }
                }
            }
        }}
    }
}
