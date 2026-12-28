package com.googlecode.dex2jar.test;

import com.googlecode.d2j.DexConstants;
import com.googlecode.d2j.dex.Dex2jar;
import com.googlecode.d2j.node.DexFileNode;
import com.googlecode.d2j.reader.BaseDexFileReader;
import com.googlecode.d2j.smali.Smali;
import com.googlecode.d2j.visitors.DexFileVisitor;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Runs code which ART accepts, but the JVM rejects if it is translated as it is.
 */
public class JvmVerifierTest {

    @TempDir
    Path dir;

    private URLClassLoader load(String resource) throws Exception {
        DexFileNode dex = new DexFileNode();
        dex.dexVersion = DexConstants.DEX_038;
        try (InputStream in = getClass().getResourceAsStream("/jvm/" + resource)) {
            Smali.smaliFile(resource, in, dex);
        }
        Dex2jar.from(new NodeReader(dex)).computeFrames(true).to(dir);
        return new URLClassLoader(new URL[]{dir.toUri().toURL()}, null);
    }

    @Test
    public void constructors() throws Exception {
        try (URLClassLoader loader = load("constructors.smali")) {
            Class<?> root = loader.loadClass("a.Root");
            Class<?> mid = loader.loadClass("a.Mid");
            Class<?> leaf = loader.loadClass("b.Leaf");

            assertConstructed(loader, mid, "", null, "object");
            assertConstructed(loader, mid, "Root(JLD)", "5x0.5", "rootOfMid", 5L, "x", 0.5);
            assertConstructed(loader, leaf, "Root(JLD)", "5x0.5", "rootOfLeaf", 5L, "x", 0.5);
            assertConstructed(loader, leaf, "Root(JLD)Mid(JLD)", "5x0.5", "midOfLeaf", 5L, "x", 0.5);
            assertConstructed(loader, leaf, "Root()Mid()", null, "inherited");
            assertConstructed(loader, leaf, "Root(I)", null, "packagePrivate", 1);

            log(loader).set(null, "");
            Object skip = loader.loadClass("b.Skip").getConstructor(long.class, String.class, double.class)
                    .newInstance(5L, "x", 0.5);
            assertEquals("Root(JLD)Skip", log(loader).get(null));
            assertEquals("5x0.5", root.getField("text").get(skip));

            Class<?> singleton = loader.loadClass("b.Singleton");
            assertEquals(singleton, singleton.getField("INSTANCE").get(null).getClass());
            assertEquals("RED", loader.loadClass("b.Color").getField("RED").get(null).toString());

            Exception failure = (Exception) call(loader, "failure", "message");
            assertEquals("b.Failure: message", failure.toString());
            assertEquals("b.Failure: none", call(loader, "failure", (Object) null).toString());
        }
    }

    @Test
    public void otherConstructorsAreUnchanged() throws Exception {
        try (URLClassLoader loader = load("constructors.smali")) {
            Class<?> root = loader.loadClass("a.Root");
            assertNotNull(root.getMethod("privateConstructor").invoke(null));
            assertTrue(Modifier.isPrivate(root.getDeclaredConstructor(boolean.class).getModifiers()));
            assertTrue(Modifier.isPublic(root.getDeclaredConstructor().getModifiers()));
            assertEquals(4, Arrays.stream(root.getDeclaredConstructors()).filter(c -> !c.isSynthetic()).count());
            assertEquals(0, loader.loadClass("a.Factory").getDeclaredConstructors().length);
            assertTrue(Arrays.stream(loader.loadClass("b.Leaf").getDeclaredConstructors())
                    .allMatch(Constructor::isSynthetic));
        }
    }

    @Test
    public void mergeWithSuperclass() throws Exception {
        try (URLClassLoader loader = load("constructors.smali")) {
            log(loader).set(null, "");
            for (String name : Arrays.asList("a.Merge", "a.MergeReversed")) {
                java.lang.reflect.Method merge = loader.loadClass(name).getMethod("merge", boolean.class);
                assertNull(merge.invoke(null, true), name);
                assertNull(merge.invoke(null, false), name);
            }
        }
    }

    @Test
    public void interfaceMethods() throws Exception {
        try (URLClassLoader loader = load("interface-methods.smali")) {
            Class<?> circle = loader.loadClass("a.Circle");
            Object instance = circle.getConstructor().newInstance();
            assertEquals("private", circle.getMethod("name").invoke(instance));
            assertEquals("static", circle.getMethod("shape").invoke(null));
            assertEquals(Comparator.naturalOrder(), circle.getMethod("library").invoke(null));
            assertNotNull(circle.getMethod("reversed").invoke(instance));
        }
    }

    private static void assertConstructed(ClassLoader loader, Class<?> type, String log, String text, String method,
                                          Object... args) throws Exception {
        log(loader).set(null, "");
        Object object = call(loader, method, args);
        assertEquals(type, object.getClass(), method);
        assertEquals(log, log(loader).get(null), method);
        assertEquals(text, type.getField("text").get(object), method);
    }

    private static java.lang.reflect.Field log(ClassLoader loader) throws Exception {
        return loader.loadClass("a.Log").getField("s");
    }

    private static Object call(ClassLoader loader, String name, Object... args) throws Exception {
        return Arrays.stream(loader.loadClass("a.Factory").getMethods())
                .filter(method -> method.getName().equals(name)).findFirst()
                .orElseThrow(() -> new NoSuchMethodException(name)).invoke(null, args);
    }

    private static class NodeReader implements BaseDexFileReader {

        private final DexFileNode dex;

        NodeReader(DexFileNode dex) {
            this.dex = dex;
        }

        @Override
        public int getDexVersion() {
            return dex.dexVersion;
        }

        @Override
        public void accept(DexFileVisitor dv) {
            dv.visitDexFileVersion(dex.dexVersion);
            dex.accept(dv);
        }

        @Override
        public List<String> getClassNames() {
            return Collections.emptyList();
        }

        @Override
        public void accept(DexFileVisitor dv, int config) {
            accept(dv);
        }

        @Override
        public void accept(DexFileVisitor dv, int classIdx, int config) {
            throw new UnsupportedOperationException();
        }

    }

}
