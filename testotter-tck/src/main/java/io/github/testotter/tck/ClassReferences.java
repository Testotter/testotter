package io.github.testotter.tck;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Lists the classes a class file refers to, from the {@code CONSTANT_Class} entries of its constant
 * pool (JVMS §4.4), so the contracts need no bytecode library (LLD §29).
 */
final class ClassReferences {

  private static final int UTF8 = 1;
  private static final int CLASS = 7;
  private static final int LONG = 5;
  private static final int DOUBLE = 6;

  private ClassReferences() {}

  /**
   * Returns the classes that a class and every class of its package it refers to, directly or
   * through each other, refer to.
   *
   * @param type the class to start from
   * @return the internal names (such as {@code java/io/File}) of every referenced class, sorted
   */
  // The rule's own loader holds its class files; the context class loader may not.
  @SuppressWarnings("PMD.UseProperClassLoader")
  static Set<String> closure(final Class<?> type) {
    final String packagePrefix = type.getPackageName().replace('.', '/') + "/";
    final ClassLoader loader = type.getClassLoader();
    final Set<String> seen = new LinkedHashSet<>();
    final Set<String> references = new TreeSet<>();
    final Deque<String> queue = new ArrayDeque<>();
    queue.add(type.getName().replace('.', '/'));
    while (!queue.isEmpty()) {
      final String name = queue.poll();
      if (!seen.add(name)) {
        continue;
      }
      for (final String reference : referencesOf(loader, name)) {
        references.add(reference);
        if (reference.startsWith(packagePrefix)
            && reference.indexOf('/', packagePrefix.length()) < 0) {
          queue.add(reference);
        }
      }
    }
    return references;
  }

  static List<String> referencesOf(final ClassLoader loader, final String name) {
    final InputStream in = loader.getResourceAsStream(name + ".class");
    if (in == null) {
      return List.of();
    }
    try (in) {
      return parse(new DataInputStream(in));
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read the class file of " + name, e);
    }
  }

  /** The element class of an array descriptor such as {@code [Ljava/io/File;}. */
  private static String elementType(final String name) {
    final String element = name.replaceFirst("^\\[+", "");
    return name.startsWith("[") && element.startsWith("L")
        ? element.substring(1, element.length() - 1)
        : element;
  }

  /** Reads the constant pool and returns the names of its class entries. */
  static List<String> parse(final DataInputStream in) throws IOException {
    in.readInt(); // magic
    in.readUnsignedShort(); // minor version
    in.readUnsignedShort(); // major version
    final int count = in.readUnsignedShort();
    final String[] utf8 = new String[count];
    final List<Integer> classes = new ArrayList<>();
    int i = 1;
    while (i < count) {
      final int tag = in.readUnsignedByte();
      switch (tag) {
        case UTF8 -> utf8[i] = in.readUTF();
        case CLASS -> classes.add(in.readUnsignedShort());
        case 8, 16, 19, 20 -> in.skipBytes(2);
        case 15 -> in.skipBytes(3);
        case 3, 4, 9, 10, 11, 12, 17, 18 -> in.skipBytes(4);
        case LONG, DOUBLE -> in.skipBytes(8);
        default -> throw new IOException("unknown constant pool tag " + tag);
      }
      // A long or double takes two entries (JVMS §4.4.5).
      i += tag == LONG || tag == DOUBLE ? 2 : 1;
    }
    final List<String> names = new ArrayList<>();
    for (final int index : classes) {
      names.add(elementType(utf8[index]));
    }
    return names;
  }
}
