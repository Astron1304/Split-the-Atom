package net.multyfora.sta.radiation;

public enum RadiationType {
    ALPHA,
    BETA,
    GAMMA,
    NEUTRON;

    public double attenuationFactor() {
        return switch (this) {
            case ALPHA -> RadiationConfig.alphaFactor();
            case BETA -> RadiationConfig.betaFactor();
            case GAMMA -> 1.0D;
            case NEUTRON -> RadiationConfig.neutronFactor();
        };
    }
}
