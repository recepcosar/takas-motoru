package com.takas.domain.model;

public record Item(String id, String name, Rarity rarity, Money marketValue) { }
