package pl.cinerent.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CatalogRepositoryTest {

    @Test
    void textQueryUsesWildcardsAndAnd() {
        assertThat(CatalogRepository.textQuery("Diuna: cz")).isEqualTo("diuna% AND cz%");
    }

    @Test
    void textQueryKeepsPolishLetters() {
        assertThat(CatalogRepository.textQuery("Boże Ciało")).isEqualTo("boże% AND ciało%");
    }

    @Test
    void textQueryDropsOperatorsAndShortWords() {
        assertThat(CatalogRepository.textQuery("a & {x} ; --")).isNull();
        assertThat(CatalogRepository.textQuery(null)).isNull();
    }
}
