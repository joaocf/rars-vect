package rars.util;

/**
 * Replacement for deprecated java.util.Observer.
 */
@FunctionalInterface
public interface Observer {
    void update(Observable o, Object arg);
}
