package com.misterblusky9.suityourself.build;

public record HeadwearFit(double widthPixels, double liftPixels, double depthPixels) {
    public HeadwearFit(double widthPixels, double liftPixels) {
        this(widthPixels, liftPixels, 0.0D);
    }
}
