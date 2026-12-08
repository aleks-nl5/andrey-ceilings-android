package com.andreyceilings.app

import org.junit.Assert.*
import org.junit.Test

class StartupNotificationMailboxTest {
    private class Session
    private class Request(val id: String)

    @Test fun unboundRequestSurvivesFirstAdmissionAndRecreationButNotReplacement() {
        val mailbox = StartupNotificationMailbox<Session, Request, String> { a, b -> a.id == b.id }
        val first = Session()
        val second = Session()
        val request = Request("alert")
        mailbox.enqueue(request)
        mailbox.bind(first)
        mailbox.enqueue(Request("alert"))
        assertSame(request, mailbox.pending.value)
        mailbox.bind(first)
        assertTrue(mailbox.owns(first, request))
        mailbox.complete(first, request, "work")
        val delivery = requireNotNull(mailbox.delivery.value)
        mailbox.bind(first)
        assertSame(delivery, mailbox.delivery.value)
        mailbox.bind(second)
        assertNull(mailbox.delivery.value)
        mailbox.complete(first, request, "stale")
        assertNull(mailbox.delivery.value)
    }

    @Test fun newIntentSupersedesOldAndOnlyExactDeliveryCanBeConsumed() {
        val mailbox = StartupNotificationMailbox<Session, Request, String> { a, b -> a.id == b.id }
        val session = Session()
        val old = Request("old")
        val next = Request("next")
        mailbox.bind(session)
        mailbox.enqueue(old)
        mailbox.complete(session, old, "old")
        val oldDelivery = mailbox.delivery.value
        mailbox.enqueue(next)
        mailbox.complete(session, old, "late")
        assertSame(next, mailbox.pending.value)
        mailbox.complete(session, next, "next")
        mailbox.consume(oldDelivery)
        val current = requireNotNull(mailbox.delivery.value)
        assertEquals("next", current.result)
        mailbox.consume(current)
        assertNull(mailbox.delivery.value)
        mailbox.enqueue(old)
        mailbox.bind(null)
        assertNull(mailbox.pending.value)
        mailbox.enqueue(old)
        mailbox.bind(Session(), replacement = true)
        assertNull(mailbox.pending.value)
    }
}
