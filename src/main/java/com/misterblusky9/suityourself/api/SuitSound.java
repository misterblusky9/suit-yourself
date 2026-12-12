package com.misterblusky9.suityourself.api;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.function.Supplier;

public enum SuitSound {
    START(() -> SoundEvents.PISTON_EXTEND),
    STOP(() -> SoundEvents.PISTON_CONTRACT),
    TURN(() -> SoundEvents.WOODEN_BUTTON_CLICK_ON),
    ROTATE(() -> SoundEvents.ITEM_FRAME_ROTATE_ITEM);

    private Supplier<SoundEvent> sound;

    SuitSound(Supplier<SoundEvent> sound) {
        this.sound = sound;
    }

    public void use(Supplier<SoundEvent> replacement) {
        sound = replacement;
    }

    public SoundEvent get() {
        return sound.get();
    }
}
