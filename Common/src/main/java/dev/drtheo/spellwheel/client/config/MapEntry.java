package dev.drtheo.spellwheel.client.config;

public final class MapEntry<K, V> {
    private K key;
    private V value;

    public MapEntry(K key, V value) {
        this.key = key;
        this.value = value;
    }

    public K key() {
        return key;
    }

    public V value() {
        return value;
    }

    public void key(K key) {
        this.key = key;
    }

    public void value(V value) {
        this.value = value;
    }
}
