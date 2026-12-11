package dev.nxo26.fastnpcs.utils;

public final class Skin {

    private final String value;
    private final String signature;

    public Skin(String value, String signature) {
        this.value = value;
        this.signature = signature;
    }

    public String value() {
        return value;
    }

    public String signature() {
        return signature;
    }
}
