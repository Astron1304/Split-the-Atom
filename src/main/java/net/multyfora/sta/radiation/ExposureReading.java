package net.multyfora.sta.radiation;

public final class ExposureReading {

    public double fallout;
    public double falloutOutdoor;
    public double world;
    public double carried;
    public double neighbours;
    public double skin;
    public double shine = 1.0D;
    public double falloutFreshness;

    public double body() {
        return fallout + world + carried + neighbours;
    }

    public double detector() {
        return body() + skin;
    }

    public void addPoint(Emission emission, double distance, double depth, double scale, boolean carriedByReceiver) {
        double fade = 1.0D;
        if (emission.range() > 0.0D) {
            double ratio = distance / emission.range();
            fade = Math.max(0.0D, 1.0D - ratio * ratio);
        }
        if (fade <= 0.0D) {
            return;
        }
        double square = 1.0D / Math.max(distance * distance, 0.04D);
        double body = 0.0D;
        double skinPart = 0.0D;
        for (RadiationType type : RadiationType.values()) {
            double emitted = emission.get(type);
            if (emitted <= 0.0D) {
                continue;
            }
            double reaching = emitted * square * fade * scale * Shielding.transmission(depth, type);
            switch (type) {
                case GAMMA -> body += reaching;
                case NEUTRON -> body += reaching * RadiationConfig.neutronWeight();
                case BETA -> {
                    skinPart += reaching;
                    body += reaching * RadiationConfig.betaBody();
                }
                case ALPHA -> {
                }
            }
        }
        if (carriedByReceiver) {
            carried += body;
        } else {
            world += body;
        }
        skin += skinPart;
    }
}
