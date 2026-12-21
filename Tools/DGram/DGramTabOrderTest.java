package org.telegram.ui;

public final class DGramTabOrderTest {
    public static void main(String[] args) {
        if (!"02346".equals(DGramTabOrder.order("")) || !"02346".equals(DGramTabOrder.order("6644?"))) throw new AssertionError();
        if (!"36402".equals(DGramTabOrder.order("3640")) || DGramTabOrder.DEFAULT_VISIBLE!=13) throw new AssertionError();
        java.util.HashSet<String> states = new java.util.HashSet<>();
        java.util.ArrayDeque<String> queue = new java.util.ArrayDeque<>();
        queue.add("02346");
        while(!queue.isEmpty()){
            String order=queue.remove();
            if(!states.add(order))continue;
            if(!DGramTabOrder.order(order).equals(order))throw new AssertionError();
            for(int i=0;i<4;i++) {
                String next=DGramTabOrder.move(order,i,1);
                if(!DGramTabOrder.move(next,i+1,-1).equals(order))throw new AssertionError();
                queue.add(next);
            }
        }
        if(states.size()!=120)throw new AssertionError();
        for(int i=0;i<=255;i++){
            int mask=DGramTabOrder.visibility(i);
            if(mask==0 || (mask & ~93)!=0 || ((i&93)!=0 && mask!=(i&93))) throw new AssertionError();
        }
        System.out.println("120 orders, 256 visibility inputs and recovery passed");
    }
}
