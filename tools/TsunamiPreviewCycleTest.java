package com.tarjamp.music;
import java.util.*;
public final class TsunamiPreviewCycleTest {
    static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
    public static void main(String[] args){
        TsunamiPreviewCycle<Long> cycle=new TsunamiPreviewCycle<>(v->v);
        check(cycle.step(1)==null,"empty");
        check(cycle.submit(Arrays.asList(2L,3L,5L,7L,7L),7),"initial pool");
        check(cycle.size()==4,"deduplicate");Set<Long> seen=new HashSet<>();
        Long first=cycle.step(1);seen.add(first);
        for(int i=1;i<4;i++)check(seen.add(cycle.step(1)),"no repeat");
        check(cycle.step(1).equals(first),"wrap");
        Long previous=cycle.step(-1);check(!previous.equals(first)&&cycle.step(1).equals(first),"reverse");
        check(cycle.select(99L)==null&&!cycle.contains(99L),"no excluded seed");
        check(!cycle.submit(Arrays.asList(7L,5L,3L,2L),99),"retain order on recount");
        check(cycle.submit(Arrays.asList(3L,5L),10),"filter changed");
        for(int i=0;i<6;i++)check(Arrays.asList(3L,5L).contains(cycle.step(1)),"no out of filter");
        cycle.clear();check(cycle.size()==0,"clear");
        System.out.println("TsunamiPreviewCycleTest passed");
    }
}
