package com.acme;

/** Shapes. */
public interface Shapes {

    /** Area. */
    double area();

    default String name() {
        return "shape";
    }

    private void helper() {
    }

    /** */
    int SIDES = 0;

    /** Kinds of shape. */
    enum Kind {
        /** Round. */
        CIRCLE("c") {
            @Override
            public String toString() {
                return "circle";
            }
        },
        SQUARE("s");

        private final String code;

        Kind(String code) {
            this.code = code;
        }

        public String code() {
            return code;
        }
    }

    /** A point. */
    record Point(int x, int y) {
        public Point {
            if (x < 0) {
                throw new IllegalArgumentException();
            }
        }

        public static Point origin() {
            return new Point(0, 0);
        }
    }

    /** A marker. */
    @interface Marker {
        String value() default "";
    }

    enum Empty {
    }
}
