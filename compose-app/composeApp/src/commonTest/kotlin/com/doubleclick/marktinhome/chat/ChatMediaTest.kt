package com.doubleclick.marktinhome.chat

import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.chat.ContactCard
import com.doubleclick.domain.model.chat.Message
import com.doubleclick.domain.model.chat.MessageType
import com.doubleclick.domain.model.map.LatLng
import com.doubleclick.domain.model.upload.Upload
import com.doubleclick.domain.model.user.User
import com.doubleclick.domain.usecase.ChatUseCase
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.core.chat.OpenChat
import com.doubleclick.marktinhome.core.image.PickedImage
import com.doubleclick.marktinhome.core.media.MAX_MEDIA_BYTES
import com.doubleclick.marktinhome.core.media.PickedFile
import com.doubleclick.marktinhome.map.formatCoordinate
import com.doubleclick.marktinhome.profile.FakeUploadRepo
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.ChatEvent
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.ChatViewModel
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.SendState
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.contactBody
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.formatClock
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.parseContact
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.parseLocation
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ChatMediaTest {

    // I am user 1, chatting with user 2.
    private val repo = FakeChatRepo()
    private val uploads = FakeUploadRepo()
    private val settings = SettingsManager(MapSettings()).apply { saveSession("tok", User(id = ME, name = "Me")) }
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        OpenChat.peerId.value = null
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun TestScope.open(): ChatViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { ChatViewModel(ChatUseCase(repo), UploadUseCase(uploads), settings, PEER) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        return vm
    }

    private fun uploaded(url: String, contentType: String) {
        uploads.result = RequestState.Success(ApiBaseResponse(data = Upload(id = 3, url = url, contentType = contentType)))
    }

    /** The server's answer to a send: the message as asked, with the request's clientId. */
    private fun echoSends(firstId: Long = 100) {
        var next = firstId
        repo.sendResult = { request ->
            RequestState.Success(
                ApiBaseResponse(
                    data = Message(
                        id = next++, conversationId = 50, senderId = ME, type = request.type, body = request.body,
                        mediaUrl = request.mediaUrl, createdAt = "2026-12-25T10:00:00.000Z", clientId = request.clientId
                    )
                )
            )
        }
    }

    private fun mp4(size: Int = 1_000, mimeType: String = "video/mp4") = PickedFile(ByteArray(size), "clip.mp4", mimeType)

    @Test
    fun imageUploadsThenSendsWithUrl() = runTest {
        val vm = open()
        uploaded("/files/x.jpg", "image/jpeg")
        echoSends()
        uploads.gate = CompletableDeferred()
        vm.onEvent(ChatEvent.SendImage(PickedImage(ByteArray(10), "photo.jpg", "image/jpeg")))
        runCurrent()

        // "Uploading…": a pending IMAGE bubble with no media yet.
        val uploading = vm.state.value.items.single()
        assertEquals(SendState.SENDING, uploading.sendState)
        assertEquals(MessageType.IMAGE, uploading.message.type)
        assertNull(uploading.message.mediaUrl)
        assertTrue(repo.sendRequests.isEmpty())

        uploads.gate!!.complete(Unit)
        runCurrent()
        assertEquals(listOf(Triple(10, "photo.jpg", "image/jpeg")), uploads.uploads)
        val request = repo.sendRequests.single()
        assertEquals(MessageType.IMAGE, request.type)
        assertEquals("/files/x.jpg", request.mediaUrl)
        assertNull(request.body)
        assertEquals(uploading.localKey, request.clientId)
        val sent = vm.state.value.items.single()
        assertEquals(SendState.SENT, sent.sendState)
        assertEquals("/files/x.jpg", sent.message.mediaUrl)
    }

    @Test
    fun tooLargeVideoRejectedBeforeUpload() = runTest {
        val vm = open()
        vm.onEvent(ChatEvent.SendFile(mp4(size = 51 * 1024 * 1024), MessageType.VIDEO))
        runCurrent()
        assertEquals("chat_file_too_large", vm.state.value.message)
        assertTrue(uploads.uploads.isEmpty())
        assertTrue(vm.state.value.items.isEmpty())

        // 50 MB is still allowed.
        vm.onEvent(ChatEvent.ClearMessage)
        vm.onEvent(ChatEvent.SendFile(mp4(size = MAX_MEDIA_BYTES), MessageType.VIDEO))
        runCurrent()
        assertEquals(1, uploads.uploads.size)
    }

    @Test
    fun nonMp4VideoRejected() = runTest {
        val vm = open()
        vm.onEvent(ChatEvent.SendFile(mp4(mimeType = "video/3gpp"), MessageType.VIDEO))
        runCurrent()
        // The key of "This video format isn't supported.".
        assertEquals("chat_video_unsupported", vm.state.value.message)
        assertTrue(uploads.uploads.isEmpty())
    }

    @Test
    fun onlyPdfFilesAreSentWithTheirNameAsBody() = runTest {
        val vm = open()
        vm.onEvent(ChatEvent.SendFile(PickedFile(ByteArray(5), "notes.docx", "application/msword"), MessageType.FILE))
        runCurrent()
        assertEquals("chat_pdf_only", vm.state.value.message)
        assertTrue(uploads.uploads.isEmpty())

        uploaded("/files/a.pdf", "application/pdf")
        echoSends()
        vm.onEvent(ChatEvent.SendFile(PickedFile(ByteArray(5), "Invoice 12.pdf", "application/pdf"), MessageType.FILE))
        runCurrent()
        val request = repo.sendRequests.single()
        assertEquals(MessageType.FILE, request.type)
        assertEquals("Invoice 12.pdf", request.body)
        assertEquals("/files/a.pdf", request.mediaUrl)
    }

    @Test
    fun voiceIsUploadedAsAudioMp4() = runTest {
        val vm = open()
        uploaded("/files/v.m4a", "audio/mp4")
        echoSends()
        vm.onEvent(ChatEvent.SendFile(PickedFile(ByteArray(7), "voice.m4a", "audio/mp4"), MessageType.VOICE))
        runCurrent()
        assertEquals(listOf(Triple(7, "voice.m4a", "audio/mp4")), uploads.uploads)
        val request = repo.sendRequests.single()
        assertEquals(MessageType.VOICE, request.type)
        assertEquals("/files/v.m4a", request.mediaUrl)
    }

    @Test
    fun retryAfterSendFailureSkipsUpload() = runTest {
        val vm = open()
        uploaded("/files/x.mp4", "video/mp4")
        repo.sendResult = { RequestState.Error("offline") }
        vm.onEvent(ChatEvent.SendFile(mp4(), MessageType.VIDEO))
        runCurrent()
        val failed = vm.state.value.items.single()
        assertEquals(SendState.FAILED, failed.sendState)
        // The upload is done: the failed bubble already has its media.
        assertEquals("/files/x.mp4", failed.message.mediaUrl)

        echoSends()
        vm.onEvent(ChatEvent.Retry(failed.localKey))
        runCurrent()

        assertEquals(1, uploads.uploads.size)
        assertEquals(2, repo.sendRequests.size)
        assertEquals(repo.sendRequests[0], repo.sendRequests[1])
        assertEquals(failed.localKey, repo.sendRequests[1].clientId)
        assertEquals(SendState.SENT, vm.state.value.items.single().sendState)
    }

    @Test
    fun failedUploadShowsFailedAndRetryUploadsAgain() = runTest {
        val vm = open()
        uploads.result = RequestState.Error("offline")
        vm.onEvent(ChatEvent.SendFile(mp4(), MessageType.VIDEO))
        runCurrent()
        val failed = vm.state.value.items.single()
        assertEquals(SendState.FAILED, failed.sendState)
        assertTrue(repo.sendRequests.isEmpty())
        assertTrue(vm.state.value.message.isNotEmpty())

        uploaded("/files/x.mp4", "video/mp4")
        echoSends()
        vm.onEvent(ChatEvent.Retry(failed.localKey))
        // A second tap while it is uploading starts nothing more.
        vm.onEvent(ChatEvent.Retry(failed.localKey))
        runCurrent()

        assertEquals(2, uploads.uploads.size)
        val request = repo.sendRequests.single()
        assertEquals(failed.localKey, request.clientId)
        assertEquals("/files/x.mp4", request.mediaUrl)
        assertEquals(SendState.SENT, vm.state.value.items.single().sendState)
    }

    @Test
    fun contactBodyIsJson() = runTest {
        val vm = open()
        echoSends()
        vm.onEvent(ChatEvent.SendContact(ContactCard("Sam", "0100")))
        runCurrent()
        val request = repo.sendRequests.single()
        assertEquals(MessageType.CONTACT, request.type)
        assertEquals(ContactCard("Sam", "0100"), Json.decodeFromString<ContactCard>(request.body!!))
        assertNull(request.mediaUrl)
        assertTrue(uploads.uploads.isEmpty())
    }

    @Test
    fun locationBodyFormat() = runTest {
        val vm = open()
        echoSends()
        vm.onEvent(ChatEvent.SendLocation(30.05, 31.23))
        runCurrent()
        val request = repo.sendRequests.single()
        assertEquals(MessageType.LOCATION, request.type)
        // Ruling 2: always six decimals.
        assertEquals("30.050000,31.230000", request.body)
    }

    @Test
    fun coordinatesHaveSixDecimalsAndNoExponent() {
        assertEquals("30.050000", formatCoordinate(30.05))
        assertEquals("-33.868820", formatCoordinate(-33.86882))
        assertEquals("-0.500000", formatCoordinate(-0.5))
        assertEquals("0.000010", formatCoordinate(0.00001))
        assertEquals("-0.000010", formatCoordinate(-0.00001))
        assertEquals("0.000000", formatCoordinate(-0.0000001))
        assertEquals("-179.999999", formatCoordinate(-179.999999))
        assertEquals("90.000000", formatCoordinate(90.0))
    }

    @Test
    fun locationBodyIsParsedLeniently() {
        assertEquals(LatLng(30.05, 31.23), parseLocation("30.050000,31.230000"))
        assertEquals(LatLng(30.05, 31.23), parseLocation("30.05,31.23"))
        assertEquals(LatLng(-1.5, 2.0), parseLocation(" -1.5 , 2 "))
        assertNull(parseLocation("north"))
        assertNull(parseLocation("91,0"))
        assertNull(parseLocation(null))
    }

    @Test
    fun contactCardIsCheckedAndReadBack() {
        // No phone: nothing to send. No name: the number is the name. Too long: cut to the backend's limits.
        assertNull(contactBody(ContactCard("Sam", "  ")))
        assertEquals(ContactCard("0100", "0100"), parseContact(contactBody(ContactCard(" ", "0100"))))
        val long = parseContact(contactBody(ContactCard("n".repeat(150), "1".repeat(40))))
        assertEquals(100, long?.name?.length)
        assertEquals(30, long?.phone?.length)
        assertNull(parseContact("not json"))
    }

    @Test
    fun clockShowsMinutesAndSeconds() {
        assertEquals("0:00", formatClock(0))
        assertEquals("0:07", formatClock(7_900))
        assertEquals("5:00", formatClock(300_000))
        assertEquals("12:05", formatClock(725_000))
    }

    private companion object {
        const val ME = 1L
        const val PEER = 2L
    }
}
