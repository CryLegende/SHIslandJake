package org.Cry_Legende.sHIslandJake;

import org.Cry_Legende.socle.Couleurs;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PhraseTest {

    @Test
    void sansCouleurNiCaractereInvisible() {
        assertEquals("Bienvenue chez moi !", Phrase.nettoyer("  &a&lBienvenue   &#FF00AAchez\n§cmoi ! "));
        assertEquals("Moi & toi", Phrase.nettoyer("Moi & toi"));
        assertEquals("a b", Phrase.nettoyer("a\u200B\u202Eb"));
        assertEquals("", Phrase.nettoyer(" &k "));
        // un code retiré n'en laisse pas apparaître un autre
        assertEquals("bc", Phrase.nettoyer("&&aabc"));
        assertEquals("batard", Phrase.nettoyer("bat&aard"));
        String nettoye = Phrase.nettoyer("&&&&llll&&#ff0000kfin");
        assertEquals(nettoye, Phrase.nettoyer(nettoye));
        assertTrue(Phrase.nettoyer("&".repeat(20_000) + "a".repeat(20_000)).length() <= 512);
        assertEquals("", Phrase.nettoyer(null));
        // un placeholder reste un texte : rien ne le lit
        assertEquals("%player_ip% {joueur}", Phrase.nettoyer("%player_ip% {joueur}"));
    }

    @Test
    void codesEnMajusculesRetires() {
        assertEquals("Shop & Casino", Phrase.nettoyer("Shop & Casino"));
        assertEquals("Shop & Casino", Phrase.nettoyer("&A&LShop &R& &CCasino&K"));
        assertEquals("Shop", Phrase.nettoyer("&#FFAA00Shop"));
        // retirer un code en majuscule peut en former un autre
        assertEquals("fin", Phrase.nettoyer("&&KKfin"));
    }

    /** Ce que l'affichage lit comme un code est retiré, tout autre « & » reste écrit. */
    @Test
    void memesCodesQueLAffichage() {
        for (char c = 33; c < 127; c++) {
            String texte = "a&" + c + "z";
            boolean code = !Couleurs.codes(texte).equals(texte);
            assertEquals(code ? "az" : texte, Phrase.nettoyer(texte), texte);
        }
    }

    @Test
    void coupeeEntreDeuxMots() {
        assertEquals(List.of("Bienvenue sur mon île,", "les shops sont à gauche"),
                Phrase.couper("Bienvenue sur mon île, les shops sont à gauche", 24));
        assertEquals(List.of("court"), Phrase.couper("court", 24));
        // un mot trop long ne déborde pas
        List<String> long1 = Phrase.couper("ah " + "x".repeat(60), 24);
        assertTrue(long1.stream().allMatch(l -> l.length() <= 24), long1.toString());
        assertEquals("ah" + "x".repeat(60), String.join("", long1).replace(" ", ""));
        assertEquals("x".repeat(48), String.join("", Phrase.couper("x".repeat(48), 24)));
    }

    @Test
    void guillemetsAutourDesLignes() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("""
                menu:
                  phrase:
                    debut: '« '
                    suite: '. '
                    fin: ' »'
                """);
        Messages m = new Messages(yaml);
        assertEquals(List.of("« Bonjour »"), Phrase.description(m, "Bonjour", 20));
        assertEquals(List.of("« un deux", ". trois »"), Phrase.description(m, "un deux trois", 8));
    }

    @Test
    void uneCommandeDePhraseEstReconnue() {
        assertTrue(JakeCommands.ecritPhrase(new String[]{"Phrase", "bonjour"}));
        assertEquals(false, JakeCommands.ecritPhrase(new String[]{"phrase"}));
        assertEquals(false, JakeCommands.ecritPhrase(new String[]{"type", "mineur"}));
        assertEquals(false, JakeCommands.ecritPhrase(new String[0]));
    }
}
