package com.nigma.gymwise.GymWise.infrastructure.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "gym_class")
public class GymClassEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "pk_id_class")
    private Integer id;

    @Column(name = "class_name")
    private String className;

    @Column(name = "description")
    private String description;

    @Column(name = "url_img")
    private String urlImg;
}
