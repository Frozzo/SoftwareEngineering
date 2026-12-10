package unolegends.model;

import java.util.Set;


public enum ModalitaDiGioco {
    NORMALE("Standard", new StandardMazzoFactory(), Set.of()),

    NO_MERCY("No Mercy", new NoMercyMazzoFactory(), Set.of(OpzionePartita.STACKING));

    private final String nome;
    private final MazzoFactory mazzoFactory;
    private final Set<OpzionePartita> opzioniObbligatorie;

    private ModalitaDiGioco(String nome, MazzoFactory mazzoFactory, Set<OpzionePartita> opzioniObbligatorie) {
        this.nome = nome;
        this.mazzoFactory = mazzoFactory;
        this.opzioniObbligatorie = Set.copyOf(opzioniObbligatorie);
    }

    public String getNome() {
        return nome;
    }

    public MazzoFactory getMazzoFactory() {
        return mazzoFactory;
    }

    public Set<OpzionePartita> getOpzioniObbligatorie() {
        return opzioniObbligatorie;
    }

    public boolean isConfigurabile(OpzionePartita opzione) {
        return !opzioniObbligatorie.contains(opzione);
    }
}
