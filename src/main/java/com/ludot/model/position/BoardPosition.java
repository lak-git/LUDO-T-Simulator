package com.ludot.model.position;


public sealed interface BoardPosition permits Base, StandardPath, HomeStretch, Home {}