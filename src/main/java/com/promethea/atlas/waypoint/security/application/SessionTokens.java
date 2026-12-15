package com.promethea.atlas.waypoint.security.application;

public record SessionTokens(AccessToken access, String refreshToken) {

    @Override
    public String toString() {
        return "SessionTokens{" + "access=" + access + ", refreshToken=***" + '}';
    }
}
