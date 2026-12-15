package org.telegram.ui;

public final class DGramTabOrderTest {
    public static void main(String[] args) {
        if (!"0463".equals(DGramTabOrder.order("")) || !"0463".equals(DGramTabOrder.order("6644?"))) throw new AssertionError();
        java.util.HashSet<String> states = new java.util.HashSet<>();
        java.util.ArrayDeque<String> queue = new java.util.ArrayDeque<>();
        queue.add("0463");
        while(!queue.isEmpty()){
            String order=queue.remove();
            if(!states.add(order))continue;
            if(!DGramTabOrder.order(order).equals(order))throw new AssertionError();
            for(int i=0;i<3;i++) {
                String next=DGramTabOrder.move(order,i,1);
                if(!DGramTabOrder.move(next,i+1,-1).equals(order))throw new AssertionError();
                queue.add(next);
            }
        }
        if(states.size()!=24)throw new AssertionError();
        for(int i=0;i<=255;i++){
            int mask=DGramTabOrder.visibility(i);
            if(mask==0 || (mask & ~89)!=0 || ((i&89)!=0 && mask!=(i&89))) throw new AssertionError();
        }
        System.out.println("24 orders, 256 visibility inputs and recovery passed");
    }
}
