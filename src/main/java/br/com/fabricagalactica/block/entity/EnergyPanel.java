package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.block.SideConfig;

/** Bloco com a tela de energia. */
public interface EnergyPanel {
    EnergyBuffer energy();

    /** FE por tick que entram ou são gerados, na média do último segundo. */
    int rateIn();

    /** FE por tick que saem, na média do último segundo. */
    int rateOut();

    /** Nulo se os lados não se escolhem. */
    SideConfig sides();

    default boolean pressSide(int button) {
        return false;
    }
}
