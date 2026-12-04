package com.huntersandgates.immersion;

import java.util.List;

/** Original decorative body-relative props, in model pixels. No item or inventory representation. */
public enum DutyKit {
    NONE(),
    DOCUMENT_POUCH(
            p(-3.8f,5.8f,-3.35f,3.1f,4.4f,.9f,0x34414E),
            p(-3.5f,6.1f,-3.55f,2.5f,3.1f,.25f,0xE2DCC8),
            p(-2.8f,5.8f,-3.65f,1.2f,.6f,.35f,0x77838F)),
    GATE_SCANNER(
            p(1.1f,6.0f,-3.8f,2.7f,4.7f,1.5f,0x303840),
            p(1.4f,6.4f,-3.95f,2.1f,2.2f,.25f,0x55CDDC),
            p(1.8f,9.25f,-3.96f,1.3f,.55f,.25f,0xDBE5EA),
            p(3.1f,5.2f,-3.4f,.35f,1.1f,.4f,0x697783)),
    EVALUATION_TABLET(
            p(-3.8f,5.0f,-3.5f,3.6f,5.6f,1.0f,0x242B34),
            p(-3.45f,5.35f,-3.66f,2.9f,4.65f,.25f,0x677DC3),
            p(-2.7f,10.3f,-3.68f,1.35f,.24f,.25f,0xD5DCEA)),
    RADIO(
            p(1.6f,1.7f,-3.55f,1.75f,3.6f,1.1f,0x252A2E),
            p(2.8f,.0f,-3.15f,.35f,1.95f,.4f,0x2D353A),
            p(1.9f,2.1f,-3.7f,1.1f,1.15f,.22f,0x8299A8),
            p(1.9f,3.8f,-3.7f,1.1f,.3f,.22f,0xAFB9B9)),
    FIELD_PACK(
            p(-3.5f,1.1f,2.7f,7f,9.1f,3.0f,0x444D37),
            p(-3.2f,1.3f,5.65f,6.4f,2.4f,.8f,0x69734F),
            p(-2.7f,6.2f,5.65f,5.4f,3.4f,.65f,0x555C45),
            p(-3.0f,.7f,-2.9f,.8f,8.5f,.35f,0x444D37),
            p(2.2f,.7f,-2.9f,.8f,8.5f,.35f,0x444D37)),
    MINING_TOOL(
            p(-3.3f,1.6f,2.8f,1.05f,10.5f,1.05f,0x896846),
            p(-3.9f,1.0f,2.7f,6.1f,1.6f,1.6f,0x9CA9AF),
            p(-4.15f,2.1f,2.8f,1.2f,1.3f,1.3f,0x78848C),
            p(1.0f,6.4f,-3.55f,2.7f,3.6f,1.0f,0x494D45)),
    SAMPLE_CASE(
            p(-3.65f,6.5f,-4.0f,3.1f,4.0f,1.5f,0x38545D),
            p(-3.5f,6.55f,-4.22f,2.8f,.75f,.35f,0x83B1BA),
            p(-2.75f,8.1f,-4.25f,1.4f,1.6f,.3f,0xA9D9E4)),
    CARGO_PACK(
            p(-3.65f,1.1f,2.65f,7.3f,10.0f,4.0f,0x686F76),
            p(-3.45f,1.3f,6.55f,6.9f,2.2f,.55f,0xB0B9C0),
            p(-3.45f,7.1f,6.55f,6.9f,1.0f,.55f,0x3C444C),
            p(-3.15f,.7f,-2.9f,.85f,9.8f,.38f,0x454B53),
            p(2.3f,.7f,-2.9f,.85f,9.8f,.38f,0x454B53)),
    MEDICAL_BAG(
            p(-3.7f,6.8f,2.7f,7.4f,4.8f,2.7f,0xE2E8EA),
            p(-3.55f,6.7f,5.3f,7.1f,.8f,.4f,0x567E85),
            p(-.6f,8.0f,5.45f,1.2f,2.7f,.3f,0x26899A),
            p(-1.35f,8.75f,5.46f,2.7f,1.2f,.3f,0x26899A)),
    PRESS_CAMERA(
            p(-2.2f,4.4f,-4.1f,4.4f,3.2f,1.6f,0x29333D),
            p(-.9f,5.1f,-5.05f,1.8f,1.8f,1.1f,0x4B697D),
            p(-.55f,5.45f,-5.24f,1.1f,1.1f,.2f,0x87B7D3),
            p(-1.5f,3.8f,-3.95f,1.35f,.7f,.65f,0x84919B));

    public record Piece(float x,float y,float z,float width,float height,float depth,int color) {
        public Piece {
            if(!Float.isFinite(x)||!Float.isFinite(y)||!Float.isFinite(z)
                    ||!Float.isFinite(width)||!Float.isFinite(height)||!Float.isFinite(depth)
                    ||width<=0||height<=0||depth<=0||x< -8||x+width>8
                    ||y< -2||y+height>14||z< -8||z+depth>8
                    ||color<0||color>0xFFFFFF)
                throw new IllegalArgumentException("Invalid decorative prop dimensions");
        }
    }
    private final List<Piece> pieces;
    DutyKit(Piece... pieces){this.pieces=List.of(pieces);}
    public List<Piece> pieces(){return pieces;}
    private static Piece p(float x,float y,float z,float w,float h,float d,int color){
        return new Piece(x,y,z,w,h,d,color);
    }
}
