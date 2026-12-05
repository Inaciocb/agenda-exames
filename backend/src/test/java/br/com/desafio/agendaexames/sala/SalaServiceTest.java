package br.com.desafio.agendaexames.sala;

import br.com.desafio.agendaexames.comum.erro.ConflitoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Cadastro de sala (spec 02). Mockito no repositório e o mapper real. */
@ExtendWith(MockitoExtension.class)
class SalaServiceTest {

    @Mock
    private SalaRepository repository;

    private SalaService service;

    @BeforeEach
    void criarService() {
        service = new SalaService(repository, new SalaMapperImpl());
    }

    /** Simula o banco: ao gravar, a sala recebe o id 5 (o próximo depois da massa inicial). */
    private void bancoGravaComId5() {
        when(repository.save(any(Sala.class))).thenAnswer(chamada -> {
            Sala sala = chamada.getArgument(0);
            ReflectionTestUtils.setField(sala, "id", 5L);
            return sala;
        });
    }

    @Test
    @DisplayName("SAL-01: cadastro de sala devolve id, nome e ativa")
    void cadastroDeSala() {
        when(repository.existeComNome("Sala RM 1")).thenReturn(false);
        bancoGravaComId5();

        SalaResponse resposta = service.cadastrar(new NovaSalaRequest("Sala RM 1", true));

        assertThat(resposta).isEqualTo(new SalaResponse(5L, "Sala RM 1", true));
    }

    @Test
    @DisplayName("SAL-02: sala sem 'ativa' é gravada ativa")
    void ativaPorPadrao() {
        when(repository.existeComNome("Sala RM 1")).thenReturn(false);
        bancoGravaComId5();

        SalaResponse resposta = service.cadastrar(new NovaSalaRequest("Sala RM 1", null));

        assertThat(resposta.ativa()).isTrue();
    }

    @Test
    @DisplayName("SAL-03: sala com ativa = false é gravada inativa")
    void salaInativa() {
        when(repository.existeComNome("Sala RM 1")).thenReturn(false);
        bancoGravaComId5();

        SalaResponse resposta = service.cadastrar(new NovaSalaRequest("Sala RM 1", false));

        assertThat(resposta.ativa()).isFalse();
    }

    @Test
    @DisplayName("SAL-05: nome já existente é recusado com conflito, sem gravar")
    void nomeRepetido() {
        when(repository.existeComNome("Sala RX 1")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar(new NovaSalaRequest("Sala RX 1", true)))
                .isInstanceOf(ConflitoException.class)
                .hasMessage("Já existe sala com este nome");

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("SAL-06: a unicidade é consultada com o nome já sem os espaços das pontas")
    void consultaSemEspacos() {
        // A comparação sem maiúsculas é do repositório (lower, D12); o service manda o nome sem espaços.
        when(repository.existeComNome("sala rx 1")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar(new NovaSalaRequest(" sala rx 1 ", true)))
                .isInstanceOf(ConflitoException.class)
                .hasMessage("Já existe sala com este nome");

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("SAL-06: o nome é gravado sem os espaços das pontas")
    void gravaSemEspacos() {
        when(repository.existeComNome("Sala RM 1")).thenReturn(false);
        bancoGravaComId5();

        service.cadastrar(new NovaSalaRequest("  Sala RM 1  ", true));

        ArgumentCaptor<Sala> gravada = ArgumentCaptor.forClass(Sala.class);
        verify(repository).save(gravada.capture());
        assertThat(gravada.getValue().getNome()).isEqualTo("Sala RM 1");
    }
}
