package com.orchestrix.notification.messaging;

import com.orchestrix.common.events.TaskFailedEvent;
import com.orchestrix.common.events.WorkflowCompletedEvent;
import com.orchestrix.common.events.WorkflowFailedEvent;
import com.orchestrix.notification.notifier.NotificationSender;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class WorkflowNotificationListenerTest {

    @Test
    void workflowCompletedTriggersOneNotification() {
        NotificationSender sender = Mockito.mock(NotificationSender.class);
        WorkflowNotificationListener listener = new WorkflowNotificationListener(sender);

        listener.onWorkflowCompleted(new WorkflowCompletedEvent("corr-1", 1L, "Onboarding", 99L));

        verify(sender, times(1)).send(anyString(), anyString(), anyString());
    }

    @Test
    void workflowFailedTriggersOneNotification() {
        NotificationSender sender = Mockito.mock(NotificationSender.class);
        WorkflowNotificationListener listener = new WorkflowNotificationListener(sender);

        listener.onWorkflowFailed(new WorkflowFailedEvent("corr-1", 1L, "Onboarding", 99L, 5L, "downstream unavailable"));

        verify(sender, times(1)).send(anyString(), anyString(), anyString());
    }

    @Test
    void nonFinalTaskFailureDoesNotNotify() {
        NotificationSender sender = Mockito.mock(NotificationSender.class);
        WorkflowNotificationListener listener = new WorkflowNotificationListener(sender);

        TaskFailedEvent intermediate = new TaskFailedEvent("corr-1", 1L, 5L, "timeout", 1, false);
        listener.onTaskFailed(intermediate);

        verify(sender, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void finalTaskFailureNotifies() {
        NotificationSender sender = Mockito.mock(NotificationSender.class);
        WorkflowNotificationListener listener = new WorkflowNotificationListener(sender);

        TaskFailedEvent finalFailure = new TaskFailedEvent("corr-1", 1L, 5L, "timeout", 3, true);
        listener.onTaskFailed(finalFailure);

        verify(sender, times(1)).send(anyString(), anyString(), anyString());
    }
}
