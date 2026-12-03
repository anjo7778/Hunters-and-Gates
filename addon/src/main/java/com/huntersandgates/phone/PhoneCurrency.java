package com.huntersandgates.phone;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** Informational external holdings. Never a gold wallet, exchange quote,
 * payment choice or persisted account. Each currency retains its own units. */
public final class PhoneCurrency {
    public static final int MAX_HOLDINGS=8,MAX_TYPE=96;
    public static final String CANDIDATE_VERSION="1.21-2.3.0.6";
    public enum Status { NOT_INSTALLED, UNSUPPORTED_VERSION, UNAVAILABLE, READ_ONLY }
    public record Holding(String type,long units){
        public Holding {
            if(type==null||type.isBlank()||type.length()>MAX_TYPE||!type.equals(PhoneInbox.clean(type,MAX_TYPE))
                    ||units<1)throw new IllegalArgumentException("Invalid external money holding");
        }
    }
    public record View(Status status,List<Holding> holdings,boolean partial){
        public View {
            Objects.requireNonNull(status);holdings=List.copyOf(holdings);
            if(holdings.size()>MAX_HOLDINGS||status!=Status.READ_ONLY&&(!holdings.isEmpty()||partial)
                    ||new HashSet<>(holdings.stream().map(Holding::type).toList()).size()!=holdings.size())
                throw new IllegalArgumentException("Invalid external money view");
        }
    }
    private PhoneCurrency(){}
    public static View unavailable(Status status){return new View(status,List.of(),false);}
}
