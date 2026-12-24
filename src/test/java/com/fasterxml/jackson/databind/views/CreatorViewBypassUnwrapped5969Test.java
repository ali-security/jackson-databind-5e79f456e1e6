package com.fasterxml.jackson.databind.views;

import com.fasterxml.jackson.annotation.*;
import com.fasterxml.jackson.databind.BaseMapTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

// [databind#5969] / [databind#5971]: `@JsonView` must be honored for properties
// seen during property-based-creator collection when the type also has
// `@JsonUnwrapped` properties (the "...WithUnwrapped" creator branches of
// BeanDeserializer and BuilderBasedDeserializer).
public class CreatorViewBypassUnwrapped5969Test extends BaseMapTest
{
    static class PublicV { }
    static class AdminV extends PublicV { }

    static class Address {
        public String street;
    }

    // Regular POJO: 2-arg property-based creator (one view-restricted creator
    // parameter), view-restricted setter and an unwrapped property
    static class UnwrappedBean {
        final String name;
        final String secret;
        protected String password;

        @JsonUnwrapped
        public Address address;

        @JsonCreator
        public UnwrappedBean(@JsonProperty("name") String n,
                @JsonProperty("secret") @JsonView(AdminV.class) String s,
                @JsonProperty("city") String c) {
            name = n;
            secret = s;
        }

        @JsonView(AdminV.class)
        public void setPassword(String p) { password = p; }
    }

    // Builder-based POJO, same shape
    @JsonDeserialize(builder = UnwrappedUser.Builder.class)
    static class UnwrappedUser {
        final String name, secret, password;
        final Address address;

        UnwrappedUser(Builder b) {
            name = b.name;
            secret = b.secret;
            password = b.password;
            address = b.address;
        }

        @JsonPOJOBuilder(withPrefix = "")
        static class Builder {
            String name, secret, password;
            Address address;

            @JsonCreator
            public Builder(@JsonProperty("name") String n,
                    @JsonProperty("secret") @JsonView(AdminV.class) String s,
                    @JsonProperty("city") String c) {
                name = n;
                secret = s;
            }

            @JsonView(AdminV.class)
            public Builder password(String p) { password = p; return this; }

            @JsonUnwrapped
            public Builder address(Address a) { address = a; return this; }

            public UnwrappedUser build() { return new UnwrappedUser(this); }
        }
    }

    private final static String ATTACK_JSON = a2q(
            "{'name':'alice','password':'BYPASS','secret':'BYPASS','city':'NY','street':'Main'}");

    private final static String ADMIN_JSON = a2q(
            "{'name':'alice','password':'OK','secret':'OK','city':'NY','street':'Main'}");

    private final ObjectMapper MAPPER = newJsonMapper();

    public void testBeanUnwrappedViewHonoredForCreatorCollection() throws Exception {
        UnwrappedBean b = MAPPER.readerFor(UnwrappedBean.class)
                .withView(PublicV.class).readValue(ATTACK_JSON);
        assertEquals("alice", b.name);
        assertNotNull(b.address);
        assertEquals("Main", b.address.street);
        assertNull("password should be hidden by active view", b.password);
        assertNull("secret should be hidden by active view", b.secret);
    }

    public void testBeanUnwrappedAdminViewStillWrites() throws Exception {
        UnwrappedBean b = MAPPER.readerFor(UnwrappedBean.class)
                .withView(AdminV.class).readValue(ADMIN_JSON);
        assertEquals("OK", b.password);
        assertEquals("OK", b.secret);
        assertEquals("Main", b.address.street);
    }

    public void testBuilderUnwrappedViewHonoredForCreatorCollection() throws Exception {
        UnwrappedUser u = MAPPER.readerFor(UnwrappedUser.class)
                .withView(PublicV.class).readValue(ATTACK_JSON);
        assertEquals("alice", u.name);
        assertNotNull(u.address);
        assertEquals("Main", u.address.street);
        assertNull("password should be hidden by active view", u.password);
        assertNull("secret should be hidden by active view", u.secret);
    }

    public void testBuilderUnwrappedAdminViewStillWrites() throws Exception {
        UnwrappedUser u = MAPPER.readerFor(UnwrappedUser.class)
                .withView(AdminV.class).readValue(ADMIN_JSON);
        assertEquals("OK", u.password);
        assertEquals("OK", u.secret);
        assertEquals("Main", u.address.street);
    }
}
