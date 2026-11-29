package cl.duocuc.pedidos.event;

import cl.duocuc.pedidos.model.Pedido;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageResponse;

/**
 * Publica el evento PEDIDO_CREADO en la cola Amazon SQS (comunicacion asincrona).
 * Una funcion AWS Lambda consume la cola y registra la notificacion al cliente.
 *
 * Si la variable SQS_QUEUE_URL esta vacia (por ejemplo, en tu PC o en las pruebas),
 * el envio se desactiva y Pedidos sigue funcionando igual.
 */
@Component
public class PedidoEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(PedidoEventPublisher.class);

    private final String queueUrl;
    private final SqsClient sqsClient;

    public PedidoEventPublisher(@Value("${aws.sqs.queue-url:}") String queueUrl,
                                @Value("${aws.region:us-east-1}") String region) {
        this.queueUrl = queueUrl;
        // Las credenciales las entrega el rol de la instancia EC2 (LabInstanceProfile), no se escriben en el codigo.
        this.sqsClient = queueUrl.isBlank() ? null : SqsClient.builder().region(Region.of(region)).build();
    }

    public void publicarPedidoCreado(Pedido pedido) {
        if (sqsClient == null) {
            log.info("SQS desactivado (SQS_QUEUE_URL vacia): no se publica el pedido {}", pedido.getId());
            return;
        }
        String mensaje = "{\"evento\":\"PEDIDO_CREADO\""
                + ",\"pedidoId\":" + pedido.getId()
                + ",\"clienteId\":" + pedido.getClienteId()
                + ",\"total\":" + pedido.getTotal().toPlainString() + "}";
        try {
            SendMessageResponse respuesta = sqsClient.sendMessage(m -> m.queueUrl(queueUrl).messageBody(mensaje));
            log.info("Evento PEDIDO_CREADO enviado a SQS: pedidoId={} messageId={}", pedido.getId(), respuesta.messageId());
        } catch (Exception e) {
            // El pedido ya quedo guardado: un fallo de la cola no debe hacer fallar la compra.
            log.warn("No se pudo publicar el pedido {} en SQS: {}", pedido.getId(), e.getMessage());
        }
    }
}
