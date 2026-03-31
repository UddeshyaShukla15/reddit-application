package com.mountblue.redditclone.controller;

import com.mountblue.redditclone.entity.Post;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.repository.UserRepository;
import com.mountblue.redditclone.service.CommentService;
import com.mountblue.redditclone.service.PostService;
import jakarta.servlet.http.HttpSession;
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

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CommentService commentService;  // directly use Impl now

//    @GetMapping("/")
//    public  String home(){
//        return "redirect:/posts/create";
//    }

//    @PostMapping("/save")
//    public String createPost(
//            @ModelAttribute Post post,
//            @RequestParam(value = "files", required = false) List<MultipartFile> files,
//            @RequestParam("userId") Long userId,
//            RedirectAttributes ra) {
//
//        try {
//            List<MultipartFile> realFiles = (files == null) ? Collections.emptyList()
//                    : files.stream()
//                    .filter(f -> f != null && !f.isEmpty())
//                    .collect(Collectors.toList());
//
//            postService.createPost(post, realFiles, userId);
//
//            System.out.println("create post");
//
//            return "redirect:/posts";
//
//        } catch (RuntimeException ex) {
//            ra.addFlashAttribute("errorMessage", ex.getMessage());
//            return "redirect:/posts/create";
//        }
//    }


    @PostMapping("/save")
    public String createPost(
            @ModelAttribute Post post,
            @RequestParam(value = "files", required = false) List<MultipartFile> files,
            HttpSession session,
            RedirectAttributes ra) {

        try {

            String email = (String) session.getAttribute("userEmail");
            System.out.println(email);

            User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("User not found"));



            List<MultipartFile> realFiles = (files == null) ? Collections.emptyList()
                    : files.stream()
                    .filter(f -> f != null && !f.isEmpty())
                    .collect(Collectors.toList());

            postService.createPost(post, realFiles, user.getId());

            return "redirect:/posts";

        } catch (RuntimeException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/posts/create";
        }
    }

    @GetMapping("/{id}")
    public String getPostById(@PathVariable Long id, Model model) {
        try {
            Post post = postService.getPostById(id);
            model.addAttribute("post", post);
            // Fetch and pass comments for this post
            model.addAttribute("comments", commentService.getCommentsByPostId(id));
            model.addAttribute("newComment", "");
            return "view-post";
        } catch (RuntimeException ex) {
            return "redirect:/posts";
        }
    }

//    @GetMapping
//    public String getAllPosts(Model model) {
//        List<Post> posts = postService.getAllPosts();
//        model.addAttribute("posts", posts);
//        return "posts";
//    }

    @GetMapping
    public String getAllPosts(Model model, HttpSession session) {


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

    @PostMapping("/update/{id}")
    public String updatePost(@PathVariable Long id,
                             @RequestParam("content") String content,
                             RedirectAttributes ra) {
        try {
            // We only pass the content to the service to ensure other fields aren't touched
            postService.updatePost(id, content);
            ra.addFlashAttribute("successMessage", "Post updated successfully!");
            return "redirect:/posts/" + id;
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("errorMessage", "Could not update post: " + ex.getMessage());
            return "redirect:/posts/edit/" + id;
        }
    }

    @GetMapping("/delete/{id}")
    public String deletePost(@PathVariable Long id) {
        postService.deletePost(id);
        return "redirect:/posts";
    }
}