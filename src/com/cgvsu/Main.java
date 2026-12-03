package com.cgvsu;

import com.cgvsu.model.Model;
import com.cgvsu.objreader.ObjReader;

import java.nio.file.Path;

public class Main {

    public static void main(String[] args) {
        Path filePath = args.length > 0
                ? Path.of(args[0])
                : Path.of("models", "pyramid.obj");

        System.out.println("Loading model ...");
        Model model = ObjReader.readFromFile(filePath);

        System.out.println("Vertices: " + model.vertices.size());
        System.out.println("Texture vertices: " + model.textureVertices.size());
        System.out.println("Normals: " + model.normals.size());
        System.out.println("Polygons: " + model.polygons.size());
    }
}
