package br.com.agendafacil.fault;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.mockito.Mockito;
import org.mockito.stubbing.Answer;

import br.com.agendafacil.repository.AppointmentRepository;

/**
 * FI-05: injeta LATÊNCIA na verificação de conflitos e dispara várias requisições simultâneas para o
 * mesmo horário. Se a verificação e a gravação não forem atômicas, mais de uma requisição passa na
 * verificação antes de qualquer uma gravar, e o mesmo horário é reservado duas vezes (viola RN04).
 */
abstract class ConcurrencyFaultSupport extends FaultInjectionSupport {

    static final int REQUISICOES_SIMULTANEAS = 5;
    static final long LATENCIA_INJETADA_MS = 300;

    /** Faz findByDateAndStatus demorar LATENCIA_INJETADA_MS antes de executar a consulta real. */
    void injetarLatenciaNaVerificacaoDeConflito(AppointmentRepository spy) {
        // Repositórios Spring Data são interfaces: o spy encaminha as chamadas ao bean real pela "resposta
        // padrão". Usamos essa resposta para executar a consulta real depois do atraso.
        Answer<?> consultaReal = Mockito.mockingDetails(spy).getMockCreationSettings().getDefaultAnswer();
        doAnswer(invocation -> {
            Thread.sleep(LATENCIA_INJETADA_MS);
            return consultaReal.answer(invocation);
        }).when(spy).findByDateAndStatus(any(), any());
    }

    /** Dispara as requisições ao mesmo tempo e devolve os status HTTP recebidos. */
    List<Integer> dispararAgendamentosSimultaneos(String data, String hora) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(REQUISICOES_SIMULTANEAS);
        CountDownLatch largada = new CountDownLatch(1);
        List<Future<Integer>> futuros = new ArrayList<>();
        for (int i = 0; i < REQUISICOES_SIMULTANEAS; i++) {
            String cliente = "Cliente concorrente " + i;
            futuros.add(pool.submit(() -> {
                largada.await();
                return agendar(cliente, CORTE_DE_CABELO, data, hora).getStatusCode().value();
            }));
        }
        largada.countDown();
        List<Integer> status = new ArrayList<>();
        for (Future<Integer> f : futuros) {
            status.add(f.get());
        }
        pool.shutdown();
        return status;
    }
}
