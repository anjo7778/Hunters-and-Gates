package com.huntersandgates.client.settings;

/** Card geometry in logical pixels; compact cards keep the action below the specialty. */
final class AcademyInstructorLayout {
    final boolean compact;
    final int pitch,cardHeight,actionX,actionY,actionWidth,specialtyY;
    private final int width;
    AcademyInstructorLayout(int width){
        if(width<120)throw new IllegalArgumentException("Invalid academy width");
        this.width=width;compact=width<290;
        pitch=compact?64:48;cardHeight=pitch-4;
        actionWidth=compact?width-28:142;
        actionX=width-actionWidth-14;actionY=compact?36:23;
        specialtyY=compact?19:28;
    }
    int specialtyWidth(boolean action){return !action||compact?width-28:actionX-20;}
}
