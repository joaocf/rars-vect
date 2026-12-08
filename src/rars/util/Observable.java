package rars.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Thread-safe replacement for deprecated java.util.Observable.
 */
public class Observable {
    private boolean changed = false;
    private final List<Observer> obs = new ArrayList<>();

    public synchronized void addObserver(Observer o) {
        if (o == null) throw new NullPointerException();
        if (!obs.contains(o)) {
            obs.add(o);
        }
    }

    public synchronized void deleteObserver(Observer o) {
        obs.remove(o);
    }

    public void notifyObservers() {
        notifyObservers(null);
    }

    public void notifyObservers(Object arg) {
        Observer[] arrLocal;
        synchronized (this) {
            if (!changed) return;
            arrLocal = obs.toArray(new Observer[0]);
            clearChanged();
        }
        for (int i = arrLocal.length - 1; i >= 0; i--) {
            arrLocal[i].update(this, arg);
        }
    }

    public synchronized void deleteObservers() {
        obs.clear();
    }

    protected synchronized void setChanged() {
        changed = true;
    }

    protected synchronized void clearChanged() {
        changed = false;
    }

    public synchronized boolean hasChanged() {
        return changed;
    }

    public synchronized int countObservers() {
        return obs.size();
    }
}
