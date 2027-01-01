package com.tarjamp.music;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Random;
import java.util.function.ToLongFunction;

/** A reversible shuffle of the *eligible* tracks, independent from the playback queue. */
final class TsunamiPreviewCycle<T> {
    private final ToLongFunction<T> id;
    private final LinkedHashMap<Long,T> candidates=new LinkedHashMap<>();
    private final ArrayList<Long> order=new ArrayList<>();
    private int cursor=-1;
    TsunamiPreviewCycle(ToLongFunction<T> id){this.id=id;}
    void clear(){candidates.clear();order.clear();cursor=-1;}
    boolean submit(List<T> tracks,long seed){
        LinkedHashMap<Long,T> next=new LinkedHashMap<>();
        for(T track:tracks)next.putIfAbsent(id.applyAsLong(track),track);
        boolean changed=!candidates.keySet().equals(next.keySet());
        Long current=cursor>=0&&cursor<order.size()?order.get(cursor):null;
        candidates.clear();candidates.putAll(next);
        if(!changed)return false;
        order.clear();order.addAll(next.keySet());Collections.shuffle(order,new Random(seed));
        cursor=-1;
        if(current!=null&&next.containsKey(current)){
            Collections.swap(order,0,order.indexOf(current));cursor=0;
        }
        return true;
    }
    boolean contains(T track){return track!=null&&candidates.containsKey(id.applyAsLong(track));}
    int size(){return order.size();}
    T select(T track){
        if(!contains(track))return null;
        cursor=order.indexOf(id.applyAsLong(track));return candidates.get(order.get(cursor));
    }
    T step(int direction){
        if(order.isEmpty())return null;
        cursor=cursor<0?(direction<0?order.size()-1:0):Math.floorMod(cursor+(direction<0?-1:1),order.size());
        return candidates.get(order.get(cursor));
    }
}
