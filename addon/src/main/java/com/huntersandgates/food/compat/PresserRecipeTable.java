package com.huntersandgates.food.compat;

import java.util.AbstractList;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.RandomAccess;
import java.util.Spliterator;
import java.util.function.Consumer;

/** Stable native table identity with one immutable, atomically published generation.
 * The pinned donor's only known table writer is its original init routine;
 * that routine builds privately. Readers never see a partial clear/add sequence. */
public final class PresserRecipeTable<E> extends AbstractList<E> implements RandomAccess {
    private volatile List<E> generation = List.of();

    public void publish(List<? extends E> completed) {
        generation = List.copyOf(completed);
    }

    @Override public E get(int index) { return generation.get(index); }
    @Override public int size() { return generation.size(); }
    @Override public Iterator<E> iterator() { return generation.iterator(); }
    @Override public ListIterator<E> listIterator(int index) { return generation.listIterator(index); }
    @Override public Spliterator<E> spliterator() { return generation.spliterator(); }
    @Override public void forEach(Consumer<? super E> action) { generation.forEach(action); }
    @Override public Object[] toArray() { return generation.toArray(); }
    @Override public <T> T[] toArray(T[] target) { return generation.toArray(target); }
    @Override public List<E> subList(int from, int to) { return generation.subList(from, to); }
}
