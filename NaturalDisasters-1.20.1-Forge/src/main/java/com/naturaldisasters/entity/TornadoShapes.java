package com.naturaldisasters.entity;

/**
 * Funnel shape of each tornado type in one place: width relative to a classic tornado of the same category,
 * how much it bends, and the width profile from the ground (t = 0) to the cloud base (t = 1):
 * {@code base + growth * t^power}. Firenadoes borrow the shape of the tornado type they were born from.
 */
public final class TornadoShapes {
    public record Shape(float core, float sway, double base, double growth, double power) {
        public float profile(double t) {
            return (float) (base + growth * Math.pow(t, power));
        }
    }

    private static final Shape CLASSIC = new Shape(1f, 1f, 0.55, 2.8, 2.3);
    private static final Shape ROPE = new Shape(0.4f, 2.2f, 0.45, 1.4, 3.5);
    private static final Shape WEDGE = new Shape(1.7f, 0.2f, 1.0, 1.1, 1.6);
    private static final Shape LANDSPOUT = new Shape(0.55f, 1.3f, 0.5, 1.6, 2.0);
    private static final Shape EL_RENO = new Shape(2.3f, 0.35f, 0.9, 1.4, 1.8);
    private static final Shape WATERSPOUT = new Shape(0.7f, 1f, 0.45, 2.2, 2.6);

    private TornadoShapes() {}

    public static Shape of(TornadoVariant variant) {
        return switch (variant) {
            case ROPE -> ROPE;
            case WEDGE -> WEDGE;
            case LANDSPOUT -> LANDSPOUT;
            case EL_RENO -> EL_RENO;
            case WATERSPOUT -> WATERSPOUT;
            default -> CLASSIC;
        };
    }
}
