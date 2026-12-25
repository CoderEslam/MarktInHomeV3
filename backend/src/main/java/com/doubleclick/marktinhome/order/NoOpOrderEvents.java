package com.doubleclick.marktinhome.order;

import org.springframework.stereotype.Component;

@Component
public class NoOpOrderEvents implements OrderEvents {
    @Override
    public void orderPlaced(Order order) {
    }

    @Override
    public void orderDecided(Order order) {
    }
}
