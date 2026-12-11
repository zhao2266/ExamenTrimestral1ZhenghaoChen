CREATE DATABASE IF NOT EXISTS veterinaria;
USE veterinaria;

CREATE TABLE mascota (
  id INT AUTO_INCREMENT PRIMARY KEY,
  nombre VARCHAR(50) NOT NULL,
  especie VARCHAR(30) NOT NULL,
  fecha_nacimiento DATE,
  nombre_dueno VARCHAR(80) NOT NULL,
  telefono_dueno VARCHAR(20),
  ultima_visita DATE
);

CREATE TABLE visita (
  id INT AUTO_INCREMENT PRIMARY KEY,
  fecha DATE NOT NULL,
  motivo VARCHAR(100),
  importe DECIMAL(8,2) NOT NULL,
  mascota_id INT NOT NULL,
  FOREIGN KEY (mascota_id) REFERENCES mascota(id)
);
