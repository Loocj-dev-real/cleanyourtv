package com.gathin.tvhome;

/** Pure circular-arc transform maths shared by the carousel view and its JVM tests. */
final class ArcCarouselMath {
    private ArcCarouselMath() { }

    static final float DEFAULT_RADIUS_DP = 260f;
    static final float ANGLE_STEP_DEG = 27f;
    static final float Y_STRETCH = 1.18f;

    static float radiusPx(float density) {
        return DEFAULT_RADIUS_DP * density;
    }

    static float offsetX(float relIndex, float radiusPx, float angleStepDeg) {
        double theta = Math.toRadians(relIndex * angleStepDeg);
        return (float) (Math.sin(theta) * radiusPx);
    }

    static float offsetY(float relIndex, float radiusPx, float angleStepDeg) {
        double theta = Math.toRadians(relIndex * angleStepDeg);
        return (float) ((1.0 - Math.cos(theta)) * radiusPx * Y_STRETCH);
    }

    static float scale(float relIndex) {
        return clamp(1f - Math.abs(relIndex) * 0.19f, 0.48f, 1f);
    }

    static float alpha(float relIndex) {
        return clamp(1f - Math.abs(relIndex) * 0.42f, 0f, 1f);
    }

    static float rotationDeg(float relIndex, float angleStepDeg) {
        return relIndex * angleStepDeg * 0.85f;
    }

    static float zIndex(float relIndex) {
        return 10f - Math.abs(relIndex);
    }

    static Transform compute(float relIndex, float radiusPx, float angleStepDeg) {
        return new Transform(offsetX(relIndex, radiusPx, angleStepDeg),
                offsetY(relIndex, radiusPx, angleStepDeg),
                rotationDeg(relIndex, angleStepDeg),
                scale(relIndex), alpha(relIndex), zIndex(relIndex));
    }

    private static float clamp(float v, float low, float high) {
        return v < low ? low : (v > high ? high : v);
    }

    static final class Transform {
        final float offsetX, offsetY, rotationDeg, scale, alpha, zIndex;

        Transform(float offsetX, float offsetY, float rotationDeg, float scale, float alpha, float zIndex) {
            this.offsetX = offsetX;
            this.offsetY = offsetY;
            this.rotationDeg = rotationDeg;
            this.scale = scale;
            this.alpha = alpha;
            this.zIndex = zIndex;
        }
    }
}
