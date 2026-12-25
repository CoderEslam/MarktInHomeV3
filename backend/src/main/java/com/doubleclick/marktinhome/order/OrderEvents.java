package com.doubleclick.marktinhome.order;

/** Hook for stage 2 push notifications. */
public interface OrderEvents {
    void orderPlaced(Order order);

    void orderDecided(Order order);
}
