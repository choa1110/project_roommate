package com.hyun.project_roommate;

import com.hyun.project_roommate.service.CampusMailer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CampusMailerTest {
    @Test
    @SuppressWarnings("unchecked")
    void restrictedRecipientIsCheckedBeforeTransport() {
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        JavaMailSender sender = mock(JavaMailSender.class);
        when(provider.getIfAvailable()).thenReturn(sender);
        when(provider.getObject()).thenReturn(sender);
        var mailer = new CampusMailer(provider, "test@example.invalid", true, "Only@campus.invalid");
        assertThrows(ResponseStatusException.class, () -> mailer.deliver("other@campus.invalid","test"));
        verifyNoInteractions(sender);
        mailer.deliver("only@campus.invalid","test");
        verify(sender).send(any(SimpleMailMessage.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void restrictedModeCannotStartWithoutRecipient() {
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        assertThrows(IllegalArgumentException.class, () -> new CampusMailer(provider,"example@example.invalid",true," "));
    }
}
