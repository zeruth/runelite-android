package lombok;

/**
 * The one runtime member of Lombok. {@code @SneakyThrows} compiles to a call to it in the catch
 * block it adds, and hub plugins do not ship the class, so without it a plugin's checked exception
 * turns into a {@code NoClassDefFoundError}.
 */
public final class Lombok {
    private Lombok() {
    }

    /** Throws {@code t} without declaring it; the return type only lets callers write {@code throw}. */
    public static RuntimeException sneakyThrow(Throwable t) {
        if (t == null) {
            throw new NullPointerException("t");
        }
        return Lombok.<RuntimeException>sneakyThrow0(t);
    }

    @SuppressWarnings("unchecked")
    private static <T extends Throwable> T sneakyThrow0(Throwable t) throws T {
        throw (T) t;
    }
}
