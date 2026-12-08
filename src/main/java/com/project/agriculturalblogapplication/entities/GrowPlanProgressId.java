package com.project.agriculturalblogapplication.entities;

import jakarta.persistence.Embeddable;

import java.io.Serializable;

@Embeddable
public record GrowPlanProgressId(long planId, long stepId) implements Serializable {}
