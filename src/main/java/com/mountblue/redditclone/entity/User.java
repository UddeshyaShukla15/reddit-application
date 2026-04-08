package com.mountblue.redditclone.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Getter
@Setter
@Table(name = "users")
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    @NotBlank(message = "Username cannot be empty")
    private String username;

    @Column(unique = true)
    @NotBlank(message = "Email cannot be empty")
    @JsonIgnore
    private String email;

    @NotBlank(message = "Password cannot be empty")
    @JsonIgnore
    private String password;

    @OneToMany(mappedBy = "user")
    @JsonIgnore
    private List<Post> post;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL)
    @JsonIgnore
    private List<Vote> votes;

    @ManyToMany
    @JoinTable(
            name = "user_followers",
            joinColumns = @JoinColumn(name = "follower_id"),
            inverseJoinColumns = @JoinColumn(name = "followed_id")
    )
    @JsonIgnore
    private Set<User> following = new HashSet<>();

    @ManyToMany(mappedBy = "following")
    @JsonIgnore
    private Set<User> followers = new HashSet<>();

    private String bio;

    private String profileImageUrl;

    private LocalDateTime createdAt = LocalDateTime.now();

    @OneToMany(mappedBy = "user")
    @JsonIgnore
    private List<Comment> comments;

    @ManyToMany(fetch = FetchType.EAGER, mappedBy = "members")
    @JsonIgnore
    private Set<Subreddit> joinedSubreddits = new HashSet<>();

    @Column(name = "banner_image_url")
    private String bannerImageUrl;

    // Inside com.mountblue.redditclone.entity.User
    @OneToMany(mappedBy = "createdBy", fetch = FetchType.EAGER)
    @JsonIgnore
    private List<Subreddit> ownedSubreddits;

    public String getBannerImageUrl() { return bannerImageUrl; }
    public void setBannerImageUrl(String bannerImageUrl) { this.bannerImageUrl = bannerImageUrl; }
}
