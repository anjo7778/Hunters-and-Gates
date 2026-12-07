package com.huntersandgates.monster.intelligence.group;

import com.huntersandgates.monster.intelligence.model.*;
import java.util.Objects;
import java.util.List;
import java.util.UUID;

/** Native adapters supply actual contact evidence; faction membership alone never transmits a thought. */
public final class GroupCommunication {
    public enum Channel { CALL, GESTURE, HIVE }
    public record Contact(UUID sender,UUID recipient,Observation.Point senderPosition,
                          Observation.Point recipientPosition,boolean sameDimension,boolean allied,
                          Channel channel,boolean signalPerceived,boolean understood,
                          double range,double trust,boolean actualHiveConnection) {
        public Contact {
            Objects.requireNonNull(sender);Objects.requireNonNull(recipient);Objects.requireNonNull(senderPosition);
            Objects.requireNonNull(recipientPosition);Objects.requireNonNull(channel);
            if (!Double.isFinite(range)||range<=0||range>128||!Double.isFinite(trust)||trust<=0||trust>1)
                throw new IllegalArgumentException("Invalid monster communication bounds");
        }
        public boolean connected() {
            return !sender.equals(recipient)&&sameDimension&&allied&&signalPerceived&&understood
                    &&senderPosition.distanceSquared(recipientPosition)<=range*range
                    &&(channel!=Channel.HIVE||actualHiveConnection);
        }
    }
    private GroupCommunication() {}

    /** Native callers submit these bounded authenticated facts through their SavedData owner. */
    public static List<Observation> reports(MonsterMind sender,MonsterMind recipient,Contact contact,
                                            long now,IntelligenceSettings settings) {
        Objects.requireNonNull(sender);Objects.requireNonNull(recipient);Objects.requireNonNull(contact);
        Objects.requireNonNull(settings);
        if (!sender.id().equals(contact.sender())||!recipient.id().equals(contact.recipient())||!contact.connected()
                ||settings.sophistication()==IntelligenceSettings.Sophistication.BASIC
                ||sender.traits().cooperation()<20||recipient.traits().cooperation()<20) return List.of();
        return sender.observationsForSharing(now,settings).stream()
                .filter(observed->observed.opponentId()!=null&&observed.sense()!=Observation.Sense.ALLY_REPORT)
                .limit(Math.min(2,settings.maxReports())).map(observed->observed.asReport(contact.trust())).toList();
    }

    /** Pure-model convenience. Native integration must use reports() and its authoritative persistence owner. */
    public static int communicate(MonsterMind sender,MonsterMind recipient,Contact contact,
                                  long now,IntelligenceSettings settings) {
        int received=0;
        for (Observation report:reports(sender,recipient,contact,now,settings))
            if (recipient.observe(report,now,settings)) received++;
        return received;
    }
}
