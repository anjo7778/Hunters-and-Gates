package com.huntersandgates.client.settings;

/** A short viewport keeps all four tabs on one row and pages the record text. */
final class GuildAdministrationLayout {
    final int columns,tabWidth,controlsTop;
    final boolean ready;
    GuildAdministrationLayout(int width,int height,int pitch){
        // Leave room for both personnel/region control rows and at least one
        // complete line above the footer, without changing Minecraft's scale.
        columns=width>=420||!ReadingLayout.canFit(height,131,pitch)?4:2;
        tabWidth=(width-16-(columns-1)*4)/columns;
        controlsTop=columns==4?64:86;
        ready=width>=200&&ReadingLayout.canFit(height,textTop(true),pitch);
    }
    int tabX(int index){return 8+(index%columns)*(tabWidth+4);}
    int tabY(int index){return 36+(index/columns)*22;}
    int textTop(boolean selectors){return controlsTop+(selectors?45:23);}
}
