package com.mountblue.redditclone.controller;

import com.mountblue.redditclone.entity.Post;
import com.mountblue.redditclone.service.PostService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/posts")
class PostController{

    @Autowired
    private PostService postService;

    @GetMapping("/")
    public  String home(){
        return "redirect:/posts/create";
    }

//    @PostMapping("/save")
//    public String createPost(@ModelAttribute Post post,
//                             @RequestParam("files") List<MultipartFile> files) {
//        postService.createPost(post, files);
//        return "redirect:/posts";
//    }

    @PostMapping("/save")
    public String createPost(
            @ModelAttribute Post post,
            @RequestParam(value = "files", required = false) List<MultipartFile> files,
            @RequestParam("userId") Long userId,
            RedirectAttributes ra) {

        try {
            // Filter out empty file entries (browser sends an empty part when no files chosen)
            List<MultipartFile> realFiles = (files == null) ? Collections.emptyList()
                    : files.stream()
                    .filter(f -> f != null && !f.isEmpty())
                    .collect(Collectors.toList());

            postService.createPost(post, realFiles, userId);

            System.out.println("create post");

            // After saving, redirect to the full post list.
            // PostController.getAllPosts() puts List<Post> in model and returns "posts".
            return "redirect:/posts";

        } catch (RuntimeException ex) {
            // On error: redirect back to create form with error message
            ra.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/posts/create";
        }
    }

//    @GetMapping("/{id}")
//    public String getPostById(@PathVariable Long id, Model model) {
//        Post post = postService.getPostById(id);
//        model.addAttribute("post", post);
//        return "view-post";
//    }

    @GetMapping("/{id}")
    public String getPostById(@PathVariable Long id, Model model) {
        try {
            Post post = postService.getPostById(id);
            model.addAttribute("post", post);
            return "view-post";   // → templates/view-post.html
        } catch (RuntimeException ex) {
            return "redirect:/posts";
        }
    }

    @GetMapping
    public String getAllPosts(Model model) {
        List<Post> posts = postService.getAllPosts();
        model.addAttribute("posts", posts);
        return "posts";
    }

    @GetMapping("/create")
    public String showCreateForm(Model model) {
        model.addAttribute("post", new Post());
        return "create-post";
    }

    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model) {
        Post post = postService.getPostById(id);
        model.addAttribute("post", post);
        return "edit-post";
    }

//    @PostMapping("/update/{id}")
//    public String updatePost(@PathVariable Long id,
//                             @ModelAttribute Post post) {
//        postService.updatePost(id, post);
//        return "redirect:/posts";
//    }


    @PostMapping("/update/{id}")
    public String updatePost(@PathVariable Long id,
                             @ModelAttribute Post post,
                             RedirectAttributes ra) {
        try {
            postService.updatePost(id, post);
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/posts/" + id;
    }

    @GetMapping("/delete/{id}")
    public String deletePost(@PathVariable Long id) {
        postService.deletePost(id);
        return "redirect:/posts";
    }
}