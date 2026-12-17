// SPDX-License-Identifier: GPL-3.0-or-later
// Test fixtures for kzstd. The trained dictionary below is the raw output of
// `python3 scripts/train_test_dict.py` (re-chunked into Base64 string constants by
// hand); the corpus and the other constants are hand-authored. The corpus is
// generic structured JSON — NO CoT / TAK content — drawn from the same distribution
// the dictionary was trained on, so libzstd compresses it using the dict's entropy
// tables (which exercises kzstd's dictionary-entropy decode path in the oracle).
package org.meshtastic.kzstd

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@OptIn(ExperimentalEncodingApi::class)
internal object TestVectors {
    /** A generous decompression cap for tests (64 KB). */
    const val MAX_DECOMPRESSED_SIZE: Int = 1 shl 16

    /** Trained-dict magic (RFC 8878 §5): 0xEC30A437, little-endian bytes. */
    val TRAINED_DICT_MAGIC: ByteArray = byteArrayOf(0x37, 0xA4.toByte(), 0x30, 0xEC.toByte())

    private val DICT_B64_CHUNKS: List<String> = listOf(
        "N6Qw7A2SUDsqEMCaJB0zMAMzMAMzBOGg4aNvrY/d0KLoR9+P1ojsRUoppZRyZ+p2oEh7IwIACAaCwWChudnwBAAEYEMGB4gcqJgTy8mjybBDBABIgAEC",
        "AAAAAAAAAJAAAAAENHNRTCajDBIAAAAAAAAAAAAAAAEAAAAEAAAACAAAACJsYXQiOi0xLjEwNjEyLCJsb24iOi0zNi44NjIxNCwibXNnIjoiYW5kIHRo",
        "ZSB0aGUgc3lzdGVtIHRoZSBhIHF1aWNrIHJlcG9ydHMifXsidHlwZSI6ImhlYXJ0YmVhdCIsInNlcSI6OTM5OTI5LCJub2RlIjoibm9kZS0yOSIsInN0",
        "YXRlIjoicG9ydHMgYnJvd24gdGhlIGV2ZXJ5IGxpbmsgYnJvd24ifXsidHlwZSI6ImFsZXJ0Iiwic2VxIjo2OTMwMjUsIm5vZGUiOiJub2RlLTU2Iiwi",
        "c3RhdGUiOiJ3YXJuIiwibGF0Ijo3My40OTMyNCwibG9uIjotMTY2LjU3Nzg4LCJtc2ciOiJyZWdpb24gYnJvd24gdGhyb3VnaHB1dCBhbmQgdGhyb3Vn",
        "aHB1dCByZXBvcnRzIHRoZSB3aGlsZSBhbmQgYSJ9eyJ0eXBlIjoiYWxlcnQiLCJzZXEiOjUxNjEyMywibm9kZSI6Im5vZGUtMDciLCJzdGF0ZSI6ImRl",
        "Z3JhZGVkIiwibGF0IjotNzAuMDUwNjEsImxvbiI6MzQuNzY2OTIsIm1zZyI6ImEgdGhlIG1vbml0b3JlZCBicm93biBhIGxhenkgbm9taW5hbCB3aGls",
        "ZSB3aGlsZSJ9eyJ0eXBlIjoicmVwb3J0Iiwic2VxIjo1NTg2OTcsIm5vZGUiOiJub2RlLTE2Iiwic3RhdGUiOiJvZmZsaW5lIiwibGF0IjoyMi44MzY3",
        "MiwibG9uIjotNTEuNjc0MTEsIm1zZyI6InF1aWNrIHF1aWNrIG1vbml0b3JlZCBqdW1wcyJ9eyJ0eXBlIjoidGVsZW1ldHJ5Iiwic2VxIjo5MTk3MTIs",
        "Im5vZGUiOiJub2RlLTU0Iiwic3RhcyBkb2cgd2hpbGUgbW9uaXRvcmVkIHdoaWxlIHRoZSBzdGFibGUgYW5kIHN0YWJsZSBicm93biBhIn17InR5cGUi",
        "OiJzdGF0dXMiLCJzZXEiOjcwODY3MSwibm9kZSI6Im5vZGUtNTEiLCJzdGF0ZSI6Im9mZmxpbmUiLCJsYXQiOjEyLjU4OTcwLCJsb24iOi0xNjguMTcy",
        "OTEsIm1zZyI6InRoZSBzdGFibGUgbGF0ZW5jeSJ9eyJ0eXBlIjoidGVsZW1ldHJ5Iiwic2VxIjo1MTkyMDAsIm5vZGUiOiJub2RlLTYxIiwic3RhdGUi",
        "OiJvayIsImxhdCI6LTE0Ljc1NzI2LCJsb24iOi0xMjcuNzM0MzQsIm1zZyI6ImJyb3duIGEgYWNyb3NzIHdoaWxlIHJlcG9ydHMgc3RhYmxlIGxhenkg",
        "dGhlIn17InR5cGUiOiJoZWFydGJlYXQiLCJzZXEiOjcxMzc1OCwibm9kZSI6Im5vZGUtNDgiLCJzdGF0ZSI6Indhcm4iLCJsYXQiOjQwLjE5MTI5LCJs",
        "b24iOjkyLjkwOTg1LCJtc2ciOiJ0aGUgbm9taW5hbCBqdW1wcyBhbmQgbm9taW5hbCB0aGUgYW5kIG92ZXIgcXVpY2sgdGhlIn17InR5cGUiOiJyZXBv",
        "cnQiLCJzZXEiOjMxNzEsIm5vZGUiOiJub2RlLTA3Iiwic3RhLjQ5NTgyLCJtc2ciOiJpbiBqdW1wcyBpbiB3aGlsZSBsYXp5IG92ZXIifXsidHlwZSI6",
        "ImV2ZW50Iiwic2VxIjozMjk1MzAsIm5vZGUiOiJub2RlLTA2Iiwic3RhdGUiOiJ1bmtub3duIiwibGF0IjoxLjE4NTkzLCJsb24iOi0yNi4zNTQzNywi",
        "bXNnIjoid2hpbGUgZG9nIGV2ZXJ5IGp1bXBzIHF1aWNrIHdoaWxlIHJlcG9ydHMgYSB0aHJvdWdocHV0IHN5c3RlbSBsYXRlbmN5IHRoZSJ9eyJ0eXBl",
        "IjoicmVwb3J0Iiwic2VxIjozMjEzODQsIm5vZGUiOiJub2RlLTQ0Iiwic3RhdGUiOiJ3YXJuIiwibGF0Ijo4My40MDA1NywibG9uIjotMTE1LjE4MjUx",
        "LCJtc2ciOiJtb25pdG9yZWQgbm9taW5hbCBkb2cganVtcHMifXsidHlwZSI6InRlbGVtZXRyeSIsInNlcSI6MTkwNjE4LCJub2RlIjoibm9kZS01NSIs",
        "InN0YXRlIjoicmVjb3ZlcmluZyIsImxhdCI6LTY3LjA0NjU0LCJsb24iOjM2LjQyMDM2LCJtc2ciOiJzdGFibGUgd2hpbGUgdGhyb3VnaHB1dCB0aGUi",
        "fXsidHlwZSI6ImFsZXJ0Iiwic2VxIjoyMTEzNDEsIm5vZGUiOiJub2RlLTExIiwic3RhIm1zZyI6ImJyb3duIHN0YWJsZSBxdWljayBub21pbmFsIGV2",
        "ZXJ5IHRocm91Z2hwdXQifXsidHlwZSI6InN0YXR1cyIsInNlcSI6Nzc3MzUwLCJub2RlIjoibm9kZS02MyIsInN0YXRlIjoid2FybiIsImxhdCI6NDQu",
        "NzMxMTMsImxvbiI6LTE0MS4xMTAwMSwibXNnIjoiYW5kIGV2ZXJ5IGV2ZXJ5IGluIGxpbmsgbGF6eSBmb3ggbGF6eSBxdWljayBkb2cgcmVnaW9uIGZv",
        "eCJ9eyJ0eXBlIjoic3RhdHVzIiwic2VxIjo2OTAwNDgsIm5vZGUiOiJub2RlLTIzIiwic3RhdGUiOiJyZWNvdmVyaW5nIiwibGF0IjotMzAuODcwOTEs",
        "ImxvbiI6LTE5LjcxOTk4LCJtc2ciOiJyZXBvcnRzIG92ZXIgYWNyb3NzIGFjcm9zcyByZXBvcnRzIHN5c3RlbSBhY3Jvc3MgdGhlIHRoZSByZWdpb24g",
        "dGhyb3VnaHB1dCBsaW5rIn17InR5cGUiOiJ0ZWxlbWV0cnkiLCJzZXEiOjE5NzcxMiwibm9kZSI6Im5vZGUtMjgiLCJzdGF0ZSI6InJlY292ZXJpbmci",
        "LCJsYXQiOi05LjI5Njg3LCJsb24iOjE3NC42NDQ4MCwibXNnIjoiYWNyb3NzIGZveCBldmVyeSB3aGlsZSBub21pNSwibG9uIjotMC4zNjYwNywibXNn",
        "IjoicmVnaW9uIG92ZXIganVtcHMgZG9nIGRvZyJ9eyJ0eXBlIjoicmVwb3J0Iiwic2VxIjo3OTQ4NjQsIm5vZGUiOiJub2RlLTQyIiwic3RhdGUiOiJv",
        "ayIsImxhdCI6LTUxLjE1MjE2LCJsb24iOi05Mi45NzEyOCwibXNnIjoidGhlIHJlcG9ydHMgZXZlcnkgZm94IHF1aWNrIGRvZyBldmVyeSBldmVyeSBl",
        "dmVyeSBtb25pdG9yZWQgZm94IGV2ZXJ5In17InR5cGUiOiJoZWFydGJlYXQiLCJzZXEiOjk4MjY4Mywibm9kZSI6Im5vZGUtMDEiLCJzdGF0ZSI6Indh",
        "cm4iLCJsYXQiOjU0LjcwOTA2LCJsb24iOjEyLjkxMTA3LCJtc2ciOiJhIGluIGxhdGVuY3kgdGhyb3VnaHB1dCBmb3ggc3RhYmxlIGluIn17InR5cGUi",
        "OiJldmVudCIsInNlcSI6OTk1OTYxLCJub2RlIjoibm9kZS0yMCIsInN0YXRlIjoib2ZmbGluZSIsImxhdCI6LTY3LjQyMzEwLCJsb24iOjQ3LjgwNzQ1",
        "LCJtc2ciOiJzeXN0ZW0gdGhlIHF1aWNrIHRocm91Z2hwdXQgbGF6eSBsaW5rIG5vbWluYWwgYWNyb3NzIHJlZ2lvbiByZXBvcnRzIGRvZyJ9NDYwNywi",
        "bG9uIjoxNDIuNTUwMTMsIm1zZyI6ImluIGxhenkgb3ZlciByZWdpb24gaW4gbW9uaXRvcmVkIHF1aWNrIGRvZyJ9eyJ0eXBlIjoiaGVhcnRiZWF0Iiwi",
        "c2VxIjoyNjY2OTAsIm5vZGUiOiJub2RlLTMyIiwic3RhdGUiOiJvayIsImxhdCI6NDAuMDM0MzIsImxvbiI6LTE1My42ODYxMiwibXNnIjoibGF6eSB0",
        "aGUgYWNyb3NzIHN0YWJsZSBsYXRlbmN5IGFjcm9zcyBicm93biB0aHJvdWdocHV0In17InR5cGUiOiJ0ZWxlbWV0cnkiLCJzZXEiOjc3Mjc3OCwibm9k",
        "ZSI6Im5vZGUtMTIiLCJzdGF0ZSI6Im9mZmxpbmUiLCJsYXQiOi03Ni44Nzk0NiwibG9uIjotNi44MDEyMSwibXNnIjoibW9uaXRvcmVkIHRoZSB0aGUg",
        "YnJvd24gYnJvd24gbW9uaXRvcmVkIn17InR5cGUiOiJldmVudCIsInNlcSI6OTk5MzYxLCJub2RlIjoibm9kZS0yOCIsInN0YXRlIjoiZGVncmFkZWQi",
        "LCJsYXQiOi0xNy4yMzU5NSwibG9uIjotNTkuMzU4NjYsIm1zZyI6InRocm91Z2hwdXQgbGF0ZW5jeSBtb25pdG9yZWQgc3RhYmxlIGluIGZveCBub21p",
        "bmFsIHRoZSJ9NjkzLCJsb24iOjk2LjQ0MzczLCJtc2ciOiJyZXBvcnRzIGZveCByZXBvcnRzIHJlcG9ydHMgc3RhYmxlIGZveCJ9eyJ0eXBlIjoiYWxl",
        "cnQiLCJzZXEiOjc2MDYxOSwibm9kZSI6Im5vZGUtNjAiLCJzdGF0ZSI6Im9mZmxpbmUiLCJsYXQiOi03Ny4xNDM0OCwibG9uIjotNjcuNzQzODUsIm1z",
        "ZyI6Im1vbml0b3JlZCBzdGFibGUgZXZlcnkgZXZlcnkgc3RhYmxlIHJlZ2lvbiBmb3gifXsidHlwZSI6InJlcG9ydCIsInNlcSI6NjAyOTM2LCJub2Rl",
        "Ijoibm9kZS0yMiIsInN0YXRlIjoid2FybiIsImxhdCI6LTIyLjA5MjA2LCJsb24iOi0xMjIuMTk4OTAsIm1zZyI6ImRvZyBldmVyeSBhY3Jvc3MgcmVw",
        "b3J0cyB0aHJvdWdocHV0IGluIHRoZSBsaW5rIGxhdGVuY3kgb3ZlciBsaW5rIn17InR5cGUiOiJldmVudCIsInNlcSI6NTY0MTQwLCJub2RlIjoibm9k",
        "ZS0xOCIsInN0YXRlIjoib2ZmbGluZSIsImxhdCI6NDMuNzQzNzgsImxvbiI6LTU1LjAxNTY5LCJtc2ciOiJpbiBhY3Jvc3MgYnJvd24gYnJvd24gbm9t",
        "aW5hbCBicm93biBkb2cgdGhlIGFuZCJ9biBkb2cgbW9uaXRvcmVkIGJyb3duIHN5c3RlbSBzdGFibGUgYWNyb3NzIn17InR5cGUiOiJldmVudCIsInNl",
        "cSI6NDI4OTM3LCJub2RlIjoibm9kZS0xNSIsInN0YXRlIjoiZGVncmFkZWQiLCJsYXQiOi0wLjAxNzc5LCJsb24iOi01MC40NzIxMCwibXNnIjoib3Zl",
        "ciB0aHJvdWdocHV0IGFuZCBmb3gifXsidHlwZSI6InN0YXR1cyIsInNlcSI6NjcxNzUsIm5vZGUiOiJub2RlLTA0Iiwic3RhdGUiOiJvZmZsaW5lIiwi",
        "bGF0Ijo3NS45OTMwNywibG9uIjo4OC4yNDk3NSwibXNnIjoic3lzdGVtIHRocm91Z2hwdXQgc3lzdGVtIG92ZXIgcXVpY2sgZm94IGxpbmsgcmVnaW9u",
        "IHRoZSB0aGUifXsidHlwZSI6InRlbGVtZXRyeSIsInNlcSI6OTQ0MDMyLCJub2RlIjoibm9kZS01OCIsInN0YXRlIjoiZGVncmFkZWQiLCJsYXQiOi01",
        "NC4wMDQzNiwibG9uIjotMTY5LjYxNDM4LCJtc2ciOiJicm93biBhIHRocm91Z2hwdXQgaW4gbGF6eSB0aHJvdWdocHV0IHN0YWJsZSBmb3ggbGF6eSBq",
        "dW1wcyJ9eyJ0eXBlIjoiYWxlcnQiLCJzZXEiOjU1NTcwNCwibm9kNy42NjQyNCwibG9uIjoxNC4zMTU0MywibXNnIjoicmVnaW9uIG5vbWluYWwgdGhl",
        "IHJlZ2lvbiBsYXRlbmN5IGxpbmsifXsidHlwZSI6ImV2ZW50Iiwic2VxIjoyMTU3NTQsIm5vZGUiOiJub2RlLTMzIiwic3RhdGUiOiJvZmZsaW5lIiwi",
        "bGF0IjotOC4zNzAzNiwibG9uIjoxNzUuMDY2MDUsIm1zZyI6InRoZSB0aGUgb3ZlciBtb25pdG9yZWQgYSBhIG92ZXIgaW4ifXsidHlwZSI6InN0YXR1",
        "cyIsInNlcSI6ODI5ODM1LCJub2RlIjoibm9kZS0xNCIsInN0YXRlIjoicmVjb3ZlcmluZyIsImxhdCI6LTg0LjcyMjM1LCJsb24iOjY2LjI1Mzc2LCJt",
        "c2ciOiJyZWdpb24gdGhlIGV2ZXJ5IHRoZSBtb25pdG9yZWQgdGhlIHRoZSBhY3Jvc3MifXsidHlwZSI6InN0YXR1cyIsInNlcSI6NjU0NjIzLCJub2Rl",
        "Ijoibm9kZS01MiIsInN0YXRlIjoib2ZmbGluZSIsImxhdCI6LTQuOTEzODUsImxvbiI6MTM3LjA5MjYzLCJtc2ciOiJqdW1wcyB0aHJvdWdocHV0IGxp",
        "bmsgcmVwb3J0cyBxdWljayBxdWljayB0aGUganVtcHMgYWNyb3NzIG5vbWluYWwgcmVnaW9ucSI6MzA2MzI0LCJub2RlIjoibm9kZS0zOCIsInN0YXRl",
        "Ijoib2siLCJsYXQiOjU3LjQxNDEwLCJsb24iOjYwLjA5MDU0LCJtc2ciOiJkb2cgcmVwb3J0cyBsYXp5IHJlZ2lvbiBqdW1wcyBhY3Jvc3Mgb3ZlciBy",
        "ZXBvcnRzIGEganVtcHMgd2hpbGUifXsidHlwZSI6InRlbGVtZXRyeSIsInNlcSI6NjgzMjM5LCJub2RlIjoibm9kZS0yNyIsInN0YXRlIjoib2ZmbGlu",
        "ZSIsImxhdCI6NDQuNzAwMTIsImxvbiI6LTEyMi4zMjk3MSwibXNnIjoib3ZlciBzeXN0ZW0gZG9nIGp1bXBzIGp1bXBzIHJlZ2lvbiBldmVyeSBub21p",
        "bmFsIHJlcG9ydHMgYnJvd24gcmVnaW9uIHRocm91Z2hwdXQifXsidHlwZSI6ImV2ZW50Iiwic2VxIjo5MTg1NzYsIm5vZGUiOiJub2RlLTQzIiwic3Rh",
        "dGUiOiJvayIsImxhdCI6LTYwLjYyMjM1LCJsb24iOi0xNzQuMDExMDMsIm1zZyI6InN5c3RlbSBmb3ggcmVwb3J0cyBzeXN0ZW0gbGluayBpbiBxdWlj",
        "ayB0aHJvdWdocHV0IHRoZSJ9eyJ0eXBlIjoic3RhdHVzIiwic2VxIjo0NDQzODUsIm5vZGUiOiJub2RlLTU4Iiwic3RhOTIyMSwibG9uIjotODQuMTg3",
        "ODYsIm1zZyI6ImxpbmsgYnJvd24gd2hpbGUgdGhyb3VnaHB1dCJ9eyJ0eXBlIjoicmVwb3J0Iiwic2VxIjozMDg3NzIsIm5vZGUiOiJub2RlLTA5Iiwi",
        "c3RhdGUiOiJkZWdyYWRlZCIsImxhdCI6LTM3LjM4MTQ4LCJsb24iOi0xNi4wODU2MSwibXNnIjoidGhlIGxpbmsgdGhlIHN0YWJsZSBvdmVyIHRoZSBy",
        "ZXBvcnRzIGxpbmsgdGhlIn17InR5cGUiOiJ0ZWxlbWV0cnkiLCJzZXEiOjEyMzEwNCwibm9kZSI6Im5vZGUtMTgiLCJzdGF0ZSI6InJlY292ZXJpbmci",
        "LCJsYXQiOi05LjUzOTk2LCJsb24iOjExOC45NjE3MSwibXNnIjoibGF0ZW5jeSBicm93biBhbmQgbGF0ZW5jeSBpbiB0aGUgcmVnaW9uIGxpbmsgdGhl",
        "IG5vbWluYWwifXsidHlwZSI6ImFsZXJ0Iiwic2VxIjo4OTg5NzQsIm5vZGUiOiJub2RlLTI2Iiwic3RhdGUiOiJvZmZsaW5lIiwibGF0Ijo0Ni44NDkw",
        "NywibG9uIjotNTUuNTExNTYsIm1zZyI6Im1vbml0b3JlZCB0aGUgc3lzdGVtIGFuZCByZXBvcnRzIHRocm91Z2hwdXQgZm94IHRoZSBxdWljayJ9MTc1",
        "OCwibG9uIjotNTQuMDU2MTEsIm1zZyI6ImFjcm9zcyB0aGUgbGF0ZW5jeSBldmVyeSB0aHJvdWdocHV0IGJyb3duIHRoZSBsYXp5IHJlZ2lvbiB0aGUg",
        "dGhyb3VnaHB1dCBtb25pdG9yZWQifXsidHlwZSI6InN0YXR1cyIsInNlcSI6NjQxODI4LCJub2RlIjoibm9kZS0wMyIsInN0YXRlIjoidW5rbm93biIs",
        "ImxhdCI6NjQuNDk1NDIsImxvbiI6LTgzLjgwOTEwLCJtc2ciOiJqdW1wcyByZXBvcnRzIGluIGJyb3duIHdoaWxlIn17InR5cGUiOiJyZXBvcnQiLCJz",
        "ZXEiOjQzNjA2Miwibm9kZSI6Im5vZGUtMDgiLCJzdGF0ZSI6InJlY292ZXJpbmciLCJsYXQiOi04Mi43MjI0NCwibG9uIjotNzQuOTk0MjAsIm1zZyI6",
        "Im92ZXIgbGF0ZW5jeSBub21pbmFsIGluIGluIn17InR5cGUiOiJldmVudCIsInNlcSI6ODE4OTUxLCJub2RlIjoibm9kZS00NSIsInN0YXRlIjoib2si",
        "LCJsYXQiOjcyLjM0OTM2LCJsb24iOi0zMi41NTc2MiwibXNnIjoibm9taW5hbCBtb25pdG9yZWQgYSBsaW5rIG92ZXIgYWNyb3NzIGxhenkgc3RhYmxl",
        "IGluIHRoZSBpbiJ9YXQiOi00NS4yNTkzMywibG9uIjo1NS45NDkwOSwibXNnIjoibGF0ZW5jeSB0aGUgbGluayBtb25pdG9yZWQgbGF0ZW5jeSBtb25p",
        "dG9yZWQgcmVnaW9uIGxhdGVuY3kifXsidHlwZSI6InN0YXR1cyIsInNlcSI6NDUwMjY0LCJub2RlIjoibm9kZS0wNCIsInN0YXRlIjoib2ZmbGluZSIs",
        "ImxhdCI6NTkuNjI1MTUsImxvbiI6MTQzLjMxMDk0LCJtc2ciOiJxdWljayBmb3ggbW9uaXRvcmVkIn17InR5cGUiOiJhbGVydCIsInNlcSI6OTYyMjks",
        "Im5vZGUiOiJub2RlLTM3Iiwic3RhdGUiOiJvZmZsaW5lIiwibGF0IjozMy44MjE1MiwibG9uIjotODcuNTY3MTMsIm1zZyI6ImZveCBicm93biB0aHJv",
        "dWdocHV0IGluIGJyb3duIHN5c3RlbSBhbmQgdGhlIHdoaWxlIHRoZSJ9eyJ0eXBlIjoic3RhdHVzIiwic2VxIjo4NjQ0NjAsIm5vZGUiOiJub2RlLTUx",
        "Iiwic3RhdGUiOiJ1bmtub3duIiwibGF0Ijo1MC4zMzE4MCwibG9uIjotNjkuNzI2NjcsIm1zZyI6ImxhdGVuY3kgbm9taW5hbCB0aGUgZG9nIGxhdGVu",
        "Y3kgZG9nIHJlcG9ydHMgYW5kIGFjcm9zcyJ9ZGUiOiJub2RlLTQxIiwic3RhdGUiOiJvayIsImxhdCI6NTIuNzg0MDYsImxvbiI6NzMuNzY5MTcsIm1z",
        "ZyI6ImFjcm9zcyBkb2cgaW4gYW5kIGJyb3duIn17InR5cGUiOiJyZXBvcnQiLCJzZXEiOjQyNTk1OCwibm9kZSI6Im5vZGUtMzYiLCJzdGF0ZSI6Indh",
        "cm4iLCJsYXQiOi0zOC45ODgzOCwibG9uIjotMTc3LjkzMzg5LCJtc2ciOiJ0aHJvdWdocHV0IHdoaWxlIGp1bXBzIHRoZSBsYXp5In17InR5cGUiOiJh",
        "bGVydCIsInNlcSI6NjkyNDYyLCJub2RlIjoibm9kZS02NCIsInN0YXRlIjoib2ZmbGluZSIsImxhdCI6LTYuNzYyNjAsImxvbiI6LTEwNC44NjU0Mywi",
        "bXNnIjoic3RhYmxlIGV2ZXJ5IHN5c3RlbSByZXBvcnRzIGEgcmVnaW9uIn17InR5cGUiOiJzdGF0dXMiLCJzZXEiOjcxMjk1OSwibm9kZSI6Im5vZGUt",
        "MjIiLCJzdGF0ZSI6InVua25vd24iLCJsYXQiOi03MS45ODE1OCwibG9uIjotMTA0Ljg3NDM4LCJtc2ciOiJqdW1wcyBsaW5rIG92ZXIgc3lzdGVtIGxh",
        "dGVuY3kgcmVwb3J0cyBsYXRlbmN5IHRoZSBzdGFibGUgbm9taW5hbCJ9OiJub2RlLTQwIiwic3RhdGUiOiJkZWdyYWRlZCIsImxhdCI6OS4wNjEwOCwi",
        "bG9uIjoxMjguNTkzOTQsIm1zZyI6ImFjcm9zcyB0aHJvdWdocHV0IHRoZSBhbmQgdGhlIHRoZSBhY3Jvc3Mgb3ZlciByZXBvcnRzIn17InR5cGUiOiJl",
        "dmVudCIsInNlcSI6NzU3ODI5LCJub2RlIjoibm9kZS0zMyIsInN0YXRlIjoib2ZmbGluZSIsImxhdCI6LTM1Ljk4MDA1LCJsb24iOjY3LjcxNTYwLCJt",
        "c2ciOiJldmVyeSBhIHN0YWJsZSJ9eyJ0eXBlIjoiaGVhcnRiZWF0Iiwic2VxIjo4MzIyNTMsIm5vZGUiOiJub2RlLTIzIiwic3RhdGUiOiJ3YXJuIiwi",
        "bGF0IjotMTQuOTEwODksImxvbiI6LTQwLjY3ODA0LCJtc2ciOiJ3aGlsZSB0aGUgZG9nIGV2ZXJ5IHF1aWNrIHN0YWJsZSB0aGUgbW9uaXRvcmVkIG92",
        "ZXIgcXVpY2sgYW5kIGo=",
    )

    /** A genuinely TRAINED zstd dictionary (Huffman + FSE entropy tables + content). */
    val trainedDict: ByteArray by lazy { Base64.decode(DICT_B64_CHUNKS.joinToString("")) }

    /**
     * [trainedDict]'s own embedded Dictionary_ID (RFC 8878 §5): the 4 little-endian
     * bytes right after the trained-dict magic number.
     */
    val trainedDictId: Int by lazy {
        val b = trainedDict
        (b[4].toInt() and 0xFF) or ((b[5].toInt() and 0xFF) shl 8) or
            ((b[6].toInt() and 0xFF) shl 16) or ((b[7].toInt() and 0xFF) shl 24)
    }

    /**
     * Structured records from the dictionary's training distribution. libzstd
     * compresses these WITH the dict (treeless literals / FSE-repeat), so decoding
     * them in kzstd drives the dictionary-entropy path.
     */
    val structured: List<ByteArray> = listOf(
        """{"type":"heartbeat","seq":648886,"node":"node-23","state":"ok","lat":-68.20110,"lon":-25.68255,"msg":"region and nominal nominal monitored the the"}""".encodeToByteArray(),
        """{"type":"alert","seq":871432,"node":"node-21","state":"offline","lat":24.37329,"lon":151.41676,"msg":"system region fox the"}""".encodeToByteArray(),
        """{"type":"telemetry","seq":891278,"node":"node-32","state":"offline","lat":52.97562,"lon":-132.17450,"msg":"region reports latency and nominal over"}""".encodeToByteArray(),
        """{"type":"telemetry","seq":979009,"node":"node-38","state":"ok","lat":-77.62734,"lon":-86.69041,"msg":"link region a fox dog the the stable quick"}""".encodeToByteArray(),
        """{"type":"alert","seq":71295,"node":"node-14","state":"warn","lat":-30.09490,"lon":-104.70441,"msg":"fox latency jumps the fox dog fox dog a fox reports throughput"}""".encodeToByteArray(),
        """{"type":"alert","seq":690387,"node":"node-02","state":"degraded","lat":27.61411,"lon":113.50328,"msg":"throughput stable while latency over dog the in and"}""".encodeToByteArray(),
    )

    /** Round-trip corpus: structured records + edge cases. */
    val corpus: List<ByteArray> = structured + listOf(
        ByteArray(0), // empty
        "a".encodeToByteArray(), // 1 byte (< MIN_MATCH)
        "ab".encodeToByteArray(), // 2 bytes
        "abc".encodeToByteArray(), // 3 bytes (== MIN_MATCH)
        "abcd".encodeToByteArray(), // 4 bytes
        ByteArray(5000) { 'A'.code.toByte() }, // highly repetitive
        (
            "Lorem ipsum dolor sit amet, consectetur adipiscing elit, sed do eiusmod " +
                "tempor incididunt ut labore et dolore magna aliqua. "
            ).repeat(8).encodeToByteArray(),
        pseudoRandom(2000), // near-incompressible (Raw_Block path)
    )

    /**
     * A real libzstd frame compressed WITH [trainedDict] using TREELESS literals
     * (litType 3 — it reuses the dictionary's Huffman table), captured from zstd-jni.
     * kzstd's own encoder does not emit treeless (dict-Huffman) literals yet, so
     * decoding THIS (in DictEntropyDecodeTest) is what drives that specific
     * dictionary-entropy decode path on EVERY target — including the Huffman
     * weight-decode the one extraction fix touched. (FSE-repeat for sequences and
     * repeat-offset codes ARE now emitted by kzstd's own encoder — see
     * SequenceRepeatModeTest / RepeatOffsetCodeTest's adoption guards.)
     */
    val treelessDictFrame: ByteArray = hexToBytes(
        "28b52ffd230d92503b9435010063010399c65a69e84756accc8c4a8508fc8f87036d206e18b8ca544a6861d98e86a8f857ef0d",
    )

    /**
     * One byte value, repeated: the RLE_Block (Block_Type 1) case — the whole
     * block collapses to a single stored byte.
     */
    val constantBytes: ByteArray = ByteArray(1500) { 'Q'.code.toByte() }

    /**
     * Twenty-six eight-byte single-letter runs. Every run compresses to the SAME
     * sequence — one literal, a 7-byte match at distance 1 (which is the initial
     * repeat-offset slot, so its offset code is 0) — so each of the three
     * LL/OF/ML symbol streams is a single repeated code (RLE, mode 1) and none
     * of those codes carries extra bits: the sequence bitstream ends up holding
     * nothing but its stop bit.
     */
    val byteRuns: ByteArray = buildString {
        for (c in 'a'..'z') append(c.toString().repeat(8))
    }.encodeToByteArray()

    /**
     * A RAW-content dictionary (no trained-dict magic ⇒ content only, no entropy
     * tables), used with [rleLiteralsSample] to reach RLE literals: every phrase
     * of the sample is a match into this content, leaving only the separator
     * bytes as literals.
     */
    val rawContentDict: ByteArray =
        "the quick brown fox jumps over the lazy dog while nominal reports stream steadily"
            .encodeToByteArray()

    /**
     * Phrases from [rawContentDict] separated by a single repeated byte. Each
     * phrase becomes a dictionary match and each separator a one-byte literal
     * run, so the block's whole literals buffer is one byte value repeated —
     * RLE literals (Literals_Block_Type 1) — while the block itself is far from
     * constant.
     */
    val rleLiteralsSample: ByteArray = (
        "A" + "the quick brown fox " +
            "A" + "jumps over the lazy " +
            "A" + "dog while nominal " +
            "A" + "reports stream steadily"
        ).encodeToByteArray()

    /**
     * ~7.8 KB of synthetic JSON telemetry records: realistic, genuinely
     * compressible payload with enough sequences (hundreds) for a block's own
     * FSE tables to repay their descriptions, and literals skewed enough for a
     * fresh Huffman table. Generated from a fixed LCG, so it is byte-identical
     * on every target.
     */
    val logRecords: ByteArray = buildRecords(60)

    /**
     * ~51 KB of the same synthetic telemetry — enough sequences (a few
     * thousand) to push the literal-length and match-length Accuracy_Log to the
     * format's ceiling, and far more than 1023 literals, so this is the
     * "raw literals + a fresh FSE table on every stream" combination, with the
     * longest table descriptions the encoder can write. Sized to stay within one
     * 128 KiB block (Block_Maximum_Size), so the case is exercised without also
     * spanning a multi-block chain.
     */
    val largeLogRecords: ByteArray = buildRecords(400)

    /**
     * Literals with FIBONACCI counts — the classic worst case for Huffman
     * depth: an unconstrained tree over them is a chain far deeper than the
     * 11-bit limit the encoder allows, so this drives the length-limiting
     * repair end to end (and through libzstd) rather than only in unit tests.
     */
    val deepSkewLiterals: ByteArray = buildDeepSkew()

    private fun buildDeepSkew(): ByteArray {
        val counts = ArrayList<Int>()
        var a = 1
        var b = 1
        while (counts.sum() + a <= 1000) {
            counts.add(a)
            val next = a + b
            a = b
            b = next
        }
        val pool = ArrayList<Byte>()
        for (s in counts.indices) repeat(counts[s]) { pool.add((s + 1).toByte()) }
        // Deterministic shuffle, so few long repeats survive for the matcher and
        // most bytes stay literals.
        var seed = 0x5EED5EED
        for (i in pool.indices.reversed()) {
            seed = (seed * 1103515245 + 12345) and 0x7FFFFFFF
            val j = (seed ushr 8) % (i + 1)
            val t = pool[i]
            pool[i] = pool[j]
            pool[j] = t
        }
        return ByteArray(pool.size) { pool[it] }
    }

    private fun buildRecords(count: Int): ByteArray {
        var seed = 0x2468ACE
        fun next(): Int {
            seed = (seed * 1103515245 + 12345) and 0x7FFFFFFF
            return seed ushr 8
        }
        val states = listOf("ok", "warn", "offline", "degraded", "recovering", "unknown")
        val words = listOf(
            "region", "latency", "throughput", "stable", "nominal",
            "monitored", "link", "quick", "fox", "dog",
        )
        val sb = StringBuilder()
        repeat(count) {
            val msg = (0 until 3 + next() % 6).joinToString(" ") { words[next() % words.size] }
            sb.append("""{"type":"telemetry","seq":""").append(next() % 1000000)
                .append(""","node":"node-""").append(next() % 64)
                .append("""","state":"""").append(states[next() % states.size])
                .append("""","lat":""").append(next() % 90).append('.').append(next() % 100000)
                .append(""","msg":"""").append(msg).append("\"}")
        }
        return sb.toString().encodeToByteArray()
    }

    /**
     * Skewed draws over ~90 byte values, with essentially no repeated
     * substrings: nearly every byte stays a literal, so the block's literals
     * exercise a wide Huffman alphabet whose counts differ by orders of
     * magnitude (long weight descriptions, and code lengths spread far enough
     * to reach the length limit).
     */
    val skewedAlphabet: ByteArray = mappedPseudoRandom(900) { r ->
        val x = r % 120
        x * x / 120
    }

    /**
     * Near-uniform draws over 127 byte values — close to the widest alphabet a
     * direct (non-FSE-compressed) Huffman_Tree_Description can carry, and the
     * least favourable shape for Huffman coding that still pays for itself.
     */
    val wideAlphabet: ByteArray = mappedPseudoRandom(900) { r -> r % 127 }

    /** The exact plaintext [treelessDictFrame] must decode to (verified by DictEntropyDecodeTest). */
    val treelessDictPlaintext: ByteArray = hexToBytes(
        "7b2274797065223a22686561727462656174222c22736571223a3634383838362c226e6f6465223a226e6f64652d3233222c227374617465223a226f6b222c226c6174223a2d36382e32303131302c226c6f6e223a2d32352e36383235352c226d7367223a22726567696f6e20616e64206e6f6d696e616c206e6f6d696e616c206d6f6e69746f7265642074686520746865227d",
    )

    private fun hexToBytes(s: String): ByteArray = ByteArray(s.length / 2) { ((s[it * 2].digitToInt(16) shl 4) or s[it * 2 + 1].digitToInt(16)).toByte() }

    /**
     * Deterministic pseudo-random bytes drawn through [toSymbol], which maps a
     * fresh LCG value to a byte value — the way to build a payload with a
     * chosen alphabet size and skew that is identical on every target.
     */
    private fun mappedPseudoRandom(n: Int, toSymbol: (Int) -> Int): ByteArray {
        var s = 0x12345678
        return ByteArray(n) {
            s = (s * 1103515245 + 12345) and 0x7FFFFFFF
            toSymbol(s ushr 8).toByte()
        }
    }

    /** Deterministic pseudo-random bytes (a 32-bit LCG) — incompressible-ish input. */
    private fun pseudoRandom(n: Int): ByteArray {
        var s = 0x12345678
        return ByteArray(n) {
            s = (s * 1103515245 + 12345) and 0x7FFFFFFF
            (s ushr 16).toByte()
        }
    }
}
