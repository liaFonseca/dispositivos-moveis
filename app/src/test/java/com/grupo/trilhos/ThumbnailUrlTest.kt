package com.grupo.trilhos

import com.grupo.trilhos.data.remote.thumbnailUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Miniaturas em dados móveis: só as fotos do media-service ganham "?size=thumb". */
class ThumbnailUrlTest {

    @Test
    fun fotoDoMediaService_pedeMiniatura() {
        assertEquals(
            "http://localhost:8080/media/files/abc.jpg?size=thumb",
            thumbnailUrl("http://localhost:8080/media/files/abc.jpg"),
        )
    }

    @Test
    fun fotosDeFora_ficamIguais() {
        val picsum = "https://picsum.photos/seed/geres/800/600"
        assertEquals(picsum, thumbnailUrl(picsum))
        assertEquals("content://media/1", thumbnailUrl("content://media/1"))
        assertNull(thumbnailUrl(null))
    }

    @Test
    fun urlComParametros_usaEComercial() {
        assertEquals(
            "http://x/media/files/a.jpg?v=2&size=thumb",
            thumbnailUrl("http://x/media/files/a.jpg?v=2"),
        )
    }
}
