import 'package:flow_mobile/features/feed/data/models/feed_post.dart';
import 'package:flow_mobile/features/feed/data/models/feed_scope.dart';
import 'package:flow_mobile/features/feed/data/models/post_comment.dart';
import 'package:flow_mobile/features/feed/data/models/recommended_author.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('FeedPost.fromJson', () {
    test('should_read_every_field_of_a_post', () {
      final post = FeedPost.fromJson({
        'id': 7,
        'authorId': 5,
        'authorName': 'Айдар Мамытов',
        'body': 'Сдал курсовую!',
        'createdAt': '2026-12-15T10:30:00Z',
        'likes': 12,
        'comments': 3,
        'likedByMe': true,
      });

      expect(post.id, 7);
      expect(post.authorId, 5);
      expect(post.authorName, 'Айдар Мамытов');
      expect(post.body, 'Сдал курсовую!');
      expect(
        post.createdAt!.isAtSameMomentAs(DateTime.utc(2026, 12, 15, 10, 30)),
        isTrue,
      );
      expect(post.createdAt!.isUtc, isFalse, reason: 'shown in local time');
      expect(post.likes, 12);
      expect(post.comments, 3);
      expect(post.likedByMe, isTrue);
    });

    test('should_use_safe_defaults_when_the_server_leaves_fields_out', () {
      final post = FeedPost.fromJson({'id': 1});

      expect(post.authorName, FeedPost.unknownAuthor);
      expect(post.body, '');
      expect(post.createdAt, isNull);
      expect(post.likes, 0);
      expect(post.comments, 0);
      expect(post.likedByMe, isFalse);
    });

    test('should_replace_a_blank_author_name_and_ignore_a_bad_time', () {
      final post = FeedPost.fromJson({
        'id': 1,
        'authorName': '   ',
        'createdAt': 'вчера',
        'likedByMe': 'yes',
      });

      expect(post.authorName, FeedPost.unknownAuthor);
      expect(post.createdAt, isNull);
      expect(post.likedByMe, isFalse, reason: 'only true means liked');
    });

    test('should_change_only_the_numbers_and_the_like_in_copyWith', () {
      final post = FeedPost.fromJson({
        'id': 7,
        'authorId': 5,
        'authorName': 'Айдар',
        'body': 'Текст',
        'likes': 1,
        'comments': 2,
      });

      final liked = post.copyWith(likedByMe: true, likes: 2);

      expect(liked.likedByMe, isTrue);
      expect(liked.likes, 2);
      expect(liked.comments, 2);
      expect(liked.id, 7);
      expect(liked.body, 'Текст');
      expect(liked.authorName, 'Айдар');
    });
  });

  group('PostComment.fromJson', () {
    test('should_read_every_field_of_a_comment', () {
      final comment = PostComment.fromJson({
        'id': 3,
        'postId': 7,
        'authorId': 4,
        'authorName': 'Тимур Асанов',
        'body': 'Поздравляю!',
        'createdAt': '2026-12-15T11:00:00Z',
      });

      expect(comment.id, 3);
      expect(comment.postId, 7);
      expect(comment.authorId, 4);
      expect(comment.authorName, 'Тимур Асанов');
      expect(comment.body, 'Поздравляю!');
      expect(
        comment.createdAt!.isAtSameMomentAs(DateTime.utc(2026, 12, 15, 11)),
        isTrue,
      );
    });

    test('should_use_safe_defaults_when_the_server_leaves_fields_out', () {
      final comment = PostComment.fromJson({'id': 3});

      expect(comment.authorName, PostComment.unknownAuthor);
      expect(comment.body, '');
      expect(comment.createdAt, isNull);
    });
  });

  group('RecommendedAuthor.fromJson', () {
    test('should_read_the_name_and_the_score', () {
      final author = RecommendedAuthor.fromJson({
        'id': 9,
        'fullName': 'Нурлан Токтогулов',
        'score': 4,
      });

      expect(author.id, 9);
      expect(author.fullName, 'Нурлан Токтогулов');
      expect(author.score, 4);
    });

    test('should_use_a_name_when_the_server_sends_none', () {
      final author = RecommendedAuthor.fromJson({'id': 9});

      expect(author.fullName, RecommendedAuthor.unknownName);
      expect(author.score, 0);
    });
  });

  test('should_name_the_scopes_as_the_server_and_the_switch_do', () {
    expect(FeedScope.all.apiName, 'ALL');
    expect(FeedScope.following.apiName, 'FOLLOWING');
    expect(FeedScope.all.label, 'Все');
    expect(FeedScope.following.label, 'Подписки');
  });
}
