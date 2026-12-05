package br.com.desafio.agendaexames.paciente;

import br.com.desafio.agendaexames.comum.erro.ConflitoException;
import br.com.desafio.agendaexames.comum.erro.DadosInvalidosException;
import br.com.desafio.agendaexames.comum.erro.NaoEncontradoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Cadastro e busca de paciente (spec 01). Mockito no repositório, Clock fixo e o mapper real. */
@ExtendWith(MockitoExtension.class)
class PacienteServiceTest {

    /**
     * "Agora" é 31/12/2029 às 23:00 em São Paulo, que já é 01/01/2030 em UTC.
     * A data fica longe da real, e o horário fica perto da meia-noite UTC. Assim os testes de PAC-09 só
     * passam se o service usar o Clock injetado e no fuso da clínica (constituição §7). Com
     * LocalDate.now() do sistema ou com UTC, eles quebram.
     */
    private static final Clock RELOGIO =
            Clock.fixed(Instant.parse("2030-01-01T02:00:00Z"), ZoneId.of("America/Sao_Paulo"));

    @Mock
    private PacienteRepository repository;

    private PacienteService service;

    @BeforeEach
    void criarService() {
        // Mapper real (código gerado pelo MapStruct), para a conversão também ser testada.
        service = new PacienteService(repository, new PacienteMapperImpl(), RELOGIO);
    }

    /** Simula o banco: ao gravar, o paciente recebe o id. */
    private void bancoGravaComId(long id) {
        when(repository.save(any(Paciente.class))).thenAnswer(chamada -> {
            Paciente paciente = chamada.getArgument(0);
            ReflectionTestUtils.setField(paciente, "id", id);
            return paciente;
        });
    }

    private static NovoPacienteRequest elisa(String cpf, LocalDate nascimento) {
        return new NovoPacienteRequest("Elisa Martins Costa", cpf, nascimento, "(11) 90000-0005", null);
    }

    // ------------------------------------------------------------------ cadastro

    @Test
    @DisplayName("PAC-01: cadastro válido devolve o id gerado, o CPF só com números e e-mail null")
    void cadastroValido() {
        when(repository.existsByCpf("90512738602")).thenReturn(false);
        bancoGravaComId(5L);

        PacienteResponse resposta = service.cadastrar(elisa("905.127.386-02", LocalDate.of(1990, 5, 5)));

        assertThat(resposta).isEqualTo(new PacienteResponse(5L, "Elisa Martins Costa", "90512738602",
                LocalDate.of(1990, 5, 5), "(11) 90000-0005", null));
    }

    @Test
    @DisplayName("PAC-02: o CPF com máscara é gravado só com números")
    void gravaCpfSoComNumeros() {
        when(repository.existsByCpf("90512738602")).thenReturn(false);
        bancoGravaComId(5L);

        service.cadastrar(elisa("905.127.386-02", LocalDate.of(1990, 5, 5)));

        ArgumentCaptor<Paciente> gravado = ArgumentCaptor.forClass(Paciente.class);
        verify(repository).save(gravado.capture());
        assertThat(gravado.getValue().getCpf()).isEqualTo("90512738602");
    }

    @Test
    @DisplayName("PAC-03: CPF inválido é recusado antes de consultar o banco")
    void cpfInvalido() {
        assertThatThrownBy(() -> service.cadastrar(elisa("529.982.247-26", LocalDate.of(1990, 5, 5))))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessage("CPF inválido");

        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("PAC-07: CPF já cadastrado, com ou sem máscara, é recusado com conflito")
    void cpfRepetido() {
        // O paciente 2 da massa tem o CPF 16899535009; aqui ele chega com máscara.
        when(repository.existsByCpf("16899535009")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar(elisa("168.995.350-09", LocalDate.of(1990, 5, 5))))
                .isInstanceOf(ConflitoException.class)
                .hasMessage("Já existe paciente com este CPF");

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("PAC-09: nascimento depois de hoje (pelo Clock da clínica) é recusado antes de consultar o banco")
    void nascimentoNoFuturo() {
        // 01/01/2030 já é "hoje" em UTC, mas ainda é amanhã em São Paulo.
        assertThatThrownBy(() -> service.cadastrar(elisa("905.127.386-02", LocalDate.of(2030, 1, 1))))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessage("A data de nascimento não pode estar no futuro");

        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("PAC-09: nascimento hoje (pelo Clock da clínica) é aceito")
    void nascimentoHoje() {
        when(repository.existsByCpf("90512738602")).thenReturn(false);
        bancoGravaComId(5L);

        PacienteResponse resposta = service.cadastrar(elisa("905.127.386-02", LocalDate.of(2029, 12, 31)));

        assertThat(resposta.dataNascimento()).isEqualTo(LocalDate.of(2029, 12, 31));
    }

    @Test
    @DisplayName("PAC-10: telefone e e-mail em branco são gravados e devolvidos como null")
    void opcionaisEmBranco() {
        when(repository.existsByCpf("90512738602")).thenReturn(false);
        bancoGravaComId(5L);

        PacienteResponse resposta = service.cadastrar(new NovoPacienteRequest(
                "Elisa Martins Costa", "905.127.386-02", LocalDate.of(1990, 5, 5), "  ", ""));

        assertThat(resposta.telefone()).isNull();
        assertThat(resposta.email()).isNull();
    }

    // ------------------------------------------------------------------ busca

    @Test
    @DisplayName("PAC-11: buscar paciente existente devolve os dados dele")
    void buscarExistente() {
        Paciente ana = Paciente.novo("Ana Paula Rocha", Cpf.de("52998224725"), LocalDate.of(1988, 3, 14),
                "(11) 90000-0001", "ana.rocha@exemplo.com", LocalDate.now(RELOGIO));
        ReflectionTestUtils.setField(ana, "id", 1L);
        when(repository.findById(1L)).thenReturn(Optional.of(ana));

        PacienteResponse resposta = service.buscar(1L);

        assertThat(resposta).isEqualTo(new PacienteResponse(1L, "Ana Paula Rocha", "52998224725",
                LocalDate.of(1988, 3, 14), "(11) 90000-0001", "ana.rocha@exemplo.com"));
    }

    @Test
    @DisplayName("PAC-12: buscar paciente inexistente dá não encontrado com o id na mensagem")
    void buscarInexistente() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscar(99L))
                .isInstanceOf(NaoEncontradoException.class)
                .hasMessage("Paciente 99 não encontrado");
    }
}
