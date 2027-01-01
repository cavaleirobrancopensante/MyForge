import java.lang.reflect.*; import java.lang.annotation.*;
public class Probe {
  @Retention(RetentionPolicy.RUNTIME) @interface N { String value() default "d"; }
  enum E { a, b { void x() {} } }
  @N("z") record R(E t, int n, @N("q") String s, java.util.List<String> l) {}
  static void p(String w, java.util.concurrent.Callable<?> c) { try { System.out.println("PROBE " + w + " = " + c.call()); } catch (Throwable e) { System.out.println("PROBE " + w + " ! " + e + " " + java.util.Arrays.toString(e.getStackTrace()).replaceAll("(.{300}).*", "$1")); } }
  public static void main(String[] a) {
    p("isRecord", () -> R.class.isRecord());
    p("rc", () -> R.class.getRecordComponents());
    p("len", () -> R.class.getRecordComponents().length);
    for (int i = 0; i < 4; i++) { final int k = i;
      p(k + " obj", () -> String.valueOf((Object) R.class.getRecordComponents()[k] == null));
      p(k + " name", () -> R.class.getRecordComponents()[k].getName());
      p(k + " type", () -> R.class.getRecordComponents()[k].getType());
      p(k + " gen", () -> R.class.getRecordComponents()[k].getGenericType());
      p(k + " sig", () -> R.class.getRecordComponents()[k].getGenericSignature());
      p(k + " acc", () -> R.class.getRecordComponents()[k].getAccessor());
      p(k + " ann", () -> R.class.getRecordComponents()[k].getAnnotation(N.class));
      p(k + " accann", () -> R.class.getRecordComponents()[k].getAccessor().getAnnotation(N.class)); }
    p("fields", () -> java.util.Arrays.toString(R.class.getDeclaredFields()));
    p("ctor", () -> java.util.Arrays.toString(R.class.getDeclaredConstructors()));
    p("enum", () -> java.util.Arrays.toString(E.class.getEnumConstants()));
    p("toString", () -> new R(E.a, 1, "x", java.util.List.of("k")));
    p("equals", () -> new R(E.a, 1, "x", null).equals(new R(E.a, 1, "x", null)));
    p("hash", () -> new R(E.a, 1, "x", null).hashCode());
    p("permitted", () -> R.class.isSealed());
    System.out.println("PROBE exit");
  }
}
