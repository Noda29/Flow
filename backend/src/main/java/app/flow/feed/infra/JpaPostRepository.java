package app.flow.feed.infra;

import app.flow.feed.domain.Post;
import app.flow.feed.domain.PostRepository;
import org.springframework.data.jpa.repository.JpaRepository;

interface JpaPostRepository extends JpaRepository<Post, Long>, PostRepository {}
