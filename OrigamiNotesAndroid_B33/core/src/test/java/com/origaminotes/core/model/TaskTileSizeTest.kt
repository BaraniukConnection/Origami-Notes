package com.origaminotes.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TaskTileSizeTest {
    private val big = NoteBlock.Task(id = "t", size = TaskTileSize.FULL)

    @Test fun `a done task moved out of the way is shown small`() {
        assertEquals(TaskTileSize.SMALL, TaskTileSize.shown(big.copy(done = true), CompletedPlacement.BOTTOM))
        assertEquals(TaskTileSize.SMALL, TaskTileSize.shown(big.copy(done = true), CompletedPlacement.TOP))
    }

    @Test fun `left in place, or not done, it keeps its size`() {
        assertEquals(TaskTileSize.FULL, TaskTileSize.shown(big.copy(done = true), CompletedPlacement.IN_PLACE))
        assertEquals(TaskTileSize.FULL, TaskTileSize.shown(big, CompletedPlacement.BOTTOM))
    }
}
