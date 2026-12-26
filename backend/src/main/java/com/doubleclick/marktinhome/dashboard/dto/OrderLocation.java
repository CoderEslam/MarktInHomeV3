package com.doubleclick.marktinhome.dashboard.dto;

public record OrderLocation(long orderId, double latitude, double longitude, String address, String recipientName) {
}
