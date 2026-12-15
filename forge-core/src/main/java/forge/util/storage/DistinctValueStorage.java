package forge.util.storage;

import forge.util.IItemReader;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Stream;

/**
 * A {@link StorageBase} whose values may sit under more than one key. Lookups by key resolve every
 * key, but walking the storage returns each value once, in key order.
 */
public class DistinctValueStorage<T> extends StorageBase<T> {
    public DistinctValueStorage(final String name0, final IItemReader<T> io) {
        super(name0, io);
    }

    private Set<T> distinctValues() {
        final Set<T> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        final Set<T> ordered = new LinkedHashSet<>();
        for (final T value : map.values()) {
            if (seen.add(value)) {
                ordered.add(value);
            }
        }
        return ordered;
    }

    @Override
    public Iterator<T> iterator() {
        return distinctValues().iterator();
    }

    @Override
    public Stream<T> stream() {
        return distinctValues().stream();
    }
}
