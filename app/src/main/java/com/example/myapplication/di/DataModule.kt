package com.example.myapplication.di

import com.example.myapplication.data.repository.MockAuthRepository
import com.example.myapplication.domain.repository.AuthRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        mockAuthRepository: MockAuthRepository   // ← on utilise le mock tant qu'il n'y a pas de vrai serveur
    ): AuthRepository
}