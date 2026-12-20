package com.nstut.firstworks;

import java.util.Map;

/** Only in the integrated client fixture. The pinned Patchouli releases expose two contents APIs. */
final class GuideProbe {
    static void check() {
        if (!Boolean.getBoolean("firstworks.testGuide")) return;
        try {
            Class<?> registry = Class.forName("vazkii.patchouli.common.book.BookRegistry");
            Object instance = registry.getField("INSTANCE").get(null);
            Map<?, ?> books = (Map<?, ?>) registry.getField("books").get(instance);
            Object book = null;
            for (Map.Entry<?, ?> entry : books.entrySet())
                if (entry.getKey().toString().equals("firstworks:field_guide")) book = entry.getValue();
            if (book == null) throw new AssertionError("Missing guide in " + books.keySet());
            Object contents;
            try {
                contents = book.getClass().getMethod("getContents").invoke(book);
            } catch (NoSuchMethodException legacy) {
                contents = book.getClass().getField("contents").get(book);
            }
            Map<?, ?> categories = (Map<?, ?>) contents.getClass().getField("categories").get(contents);
            Map<?, ?> entries = (Map<?, ?>) contents.getClass().getField("entries").get(contents);
            if (categories.size() != 8 || entries.size() != 36)
                throw new AssertionError("Guide loaded " + categories.size() + " categories and " + entries.size() + " entries");
            System.out.println("FIRSTWORKS_GUIDE_PASS");
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("Cannot inspect pinned Patchouli registry", error);
        }
    }

    private GuideProbe() {}
}
