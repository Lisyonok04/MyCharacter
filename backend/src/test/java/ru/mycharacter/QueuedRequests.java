package ru.mycharacter;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import ru.mycharacter.command.CommandProcessor;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Drive the consumer in the test transaction. BrokerDeliveryIntegrationTest covers actual AMQP delivery. */
abstract class QueuedRequests {
    @Autowired MockMvc client;
    @Autowired CommandProcessor processor;

    ResultActions complete(MockHttpServletRequestBuilder request, String owner) throws Exception {
        String location = client.perform(request).andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
        UUID id = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
        processor.process(id);
        return client.perform(get(location).with(PlayerTokens.forSubject(owner)));
    }
}
