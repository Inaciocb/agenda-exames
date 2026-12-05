package br.com.desafio.agendaexames.tipoexame;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Cadastro de tipo de exame (spec 02). Mockito no repositório e o mapper real. */
@ExtendWith(MockitoExtension.class)
class TipoExameServiceTest {

    @Mock
    private TipoExameRepository repository;

    private TipoExameService service;

    @BeforeEach
    void criarService() {
        service = new TipoExameService(repository, new TipoExameMapperImpl());
    }

    /** Simula o banco: ao gravar, o tipo de exame recebe o id 5. */
    private void bancoGravaComId5() {
        when(repository.save(any(TipoExame.class))).thenAnswer(chamada -> {
            TipoExame tipo = chamada.getArgument(0);
            ReflectionTestUtils.setField(tipo, "id", 5L);
            return tipo;
        });
    }

    @Test
    @DisplayName("TEX-01: cadastro de tipo de exame devolve id, nome e duração")
    void cadastroDeTipoDeExame() {
        bancoGravaComId5();

        TipoExameResponse resposta = service.cadastrar(new NovoTipoExameRequest("Ressonância de joelho", 40));

        assertThat(resposta).isEqualTo(new TipoExameResponse(5L, "Ressonância de joelho", 40));
    }

    @Test
    @DisplayName("TEX-01: grava o nome como veio e a duração informada (plano 01, D9)")
    void gravaComoVeio() {
        bancoGravaComId5();

        service.cadastrar(new NovoTipoExameRequest(" Raio-X de tórax ", 15));

        ArgumentCaptor<TipoExame> gravado = ArgumentCaptor.forClass(TipoExame.class);
        verify(repository).save(gravado.capture());
        assertThat(gravado.getValue().getNome()).isEqualTo(" Raio-X de tórax ");
        assertThat(gravado.getValue().getDuracaoMinutos()).isEqualTo(15);
    }
}
