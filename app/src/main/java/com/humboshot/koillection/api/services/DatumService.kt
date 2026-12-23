package com.humboshot.koillection.api.services

import com.humboshot.koillection.data.datum.Datum
import com.humboshot.koillection.data.datum.DatumWrite
import com.humboshot.koillection.data.hydra.HydraCollection
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface DatumService {
    /** The data of all items and collections of the user. */
    @GET("/api/data")
    suspend fun getData(@Query("page") page: Int = 1): Result<HydraCollection<Datum>>

    @POST("/api/data")
    suspend fun createDatum(@Body datum: DatumWrite): Result<Datum>

    @Headers("Content-Type: application/merge-patch+json")
    @PATCH("/api/data/{id}")
    suspend fun updateDatum(@Path("id") id: String, @Body datum: DatumWrite): Result<Datum>

    @DELETE("/api/data/{id}")
    suspend fun deleteDatum(@Path("id") id: String): Result<Unit>
}
