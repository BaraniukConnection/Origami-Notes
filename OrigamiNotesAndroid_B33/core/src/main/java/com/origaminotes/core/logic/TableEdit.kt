package com.origaminotes.core.logic

/**
 * The rules of a table block, as pure functions over its cells (row by row): every row as long as
 * the widest, at least one row and one column, and moves that keep each cell with its row/column.
 */
object TableEdit {

    /** Pads short rows with empty cells; an empty table becomes one empty cell. */
    fun normalise(cells: List<List<String>>): List<List<String>> {
        val width = cells.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
        if (cells.isEmpty()) return listOf(listOf(""))
        return cells.map { row -> row + List(width - row.size) { "" } }
    }

    fun setCell(cells: List<List<String>>, row: Int, column: Int, text: String): List<List<String>> =
        cells.mapIndexed { r, line -> if (r != row) line else line.mapIndexed { c, cell -> if (c == column) text else cell } }

    fun addRow(cells: List<List<String>>): List<List<String>> =
        cells + listOf(List(cells.firstOrNull()?.size ?: 1) { "" })

    fun addColumn(cells: List<List<String>>): List<List<String>> = cells.map { it + "" }

    /** Never the last row: a table keeps at least one. */
    fun deleteRow(cells: List<List<String>>, row: Int): List<List<String>> =
        if (cells.size <= 1 || row !in cells.indices) cells else cells.filterIndexed { r, _ -> r != row }

    fun deleteColumn(cells: List<List<String>>, column: Int): List<List<String>> {
        val width = cells.firstOrNull()?.size ?: 0
        if (width <= 1 || column !in 0 until width) return cells
        return cells.map { row -> row.filterIndexed { c, _ -> c != column } }
    }

    /** Row [from] goes to index [to]; the others shift to make room. */
    fun moveRow(cells: List<List<String>>, from: Int, to: Int): List<List<String>> {
        if (from !in cells.indices || to !in cells.indices || from == to) return cells
        val list = cells.toMutableList()
        list.add(to, list.removeAt(from))
        return list
    }

    fun moveColumn(cells: List<List<String>>, from: Int, to: Int): List<List<String>> {
        val width = cells.firstOrNull()?.size ?: 0
        if (from !in 0 until width || to !in 0 until width || from == to) return cells
        return cells.map { row -> row.toMutableList().apply { add(to, removeAt(from)) } }
    }
}
